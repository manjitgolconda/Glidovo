package com.glidovo.remote.core.sensors

import com.glidovo.remote.core.input.PointerAccelerator
import kotlin.math.abs
import kotlin.math.sign

enum class DisplayRotation { ROTATION_0, ROTATION_90, ROTATION_180, ROTATION_270 }

enum class AirMouseActivationMode(val label: String) {
    TOGGLE("Tap to toggle"),
    HOLD("Hold to activate"),
    PRESENTATION("Presentation laser");

    companion object {
        fun fromName(name: String?): AirMouseActivationMode =
            entries.firstOrNull { it.name == name } ?: TOGGLE
    }
}

/**
 * Enhanced Air Mouse engine: converts gyroscope angular velocity (rad/s) into HID mouse counts.
 *
 * Enhancements over upstream `hid-remote`:
 * - Display orientation compensation (`ROTATION_0` / `90` / `180` / `270`).
 * - Selectable tremor filter: [GyroFilterMode.ONE_EURO] (default), [GyroFilterMode.EMA], or raw.
 * - Automatic stationary bias estimation + manual calibration (`startCalibration`).
 * - Dedicated [recenter] method.
 * - Safe rejection of non-finite (`NaN` / `Infinity`) sensor values.
 */
class GyroPointer {

    var sensitivity: Float = 1f
    var deadZoneRadS: Float = DEFAULT_DEAD_ZONE_RAD_S
    var filterMode: GyroFilterMode = GyroFilterMode.ONE_EURO
    var displayRotation: DisplayRotation = DisplayRotation.ROTATION_0
    var autoBiasEnabled: Boolean = true

    var biasX: Float = 0f
        private set
    var biasY: Float = 0f
        private set

    var isCalibrating: Boolean = false
        private set
    private var calRemaining = 0
    private var calTotal = 0
    private var calSumX = 0f
    private var calSumY = 0f

    private val filterX = OneEuroFilter()
    private val filterY = OneEuroFilter()
    private val emaX = EmaFilter(alpha = 0.35f)
    private val emaY = EmaFilter(alpha = 0.35f)

    private var residualX = 0f
    private var residualY = 0f
    private var lastTimestampNs = -1L

    fun reset() {
        residualX = 0f
        residualY = 0f
        lastTimestampNs = -1L
        filterX.reset()
        filterY.reset()
        emaX.reset()
        emaY.reset()
    }

    /** Clears fractional residuals and filter history without losing calibrated bias. */
    fun recenter() = reset()

    fun startCalibration(sampleCount: Int = DEFAULT_CALIBRATION_SAMPLES) {
        val n = sampleCount.coerceAtLeast(10)
        calTotal = n
        calRemaining = n
        calSumX = 0f
        calSumY = 0f
        isCalibrating = true
        reset()
    }

    fun clearCalibration() {
        isCalibrating = false
        calRemaining = 0
        biasX = 0f
        biasY = 0f
    }

    /**
     * Processes raw `Sensor.TYPE_GYROSCOPE` angular rates `(wx, wy, wz)` in rad/s.
     * For portrait (`ROTATION_0`), `pitch = wx` and `yaw = wz`; rotated modes remap automatically.
     */
    fun processRaw(wx: Float, wy: Float, wz: Float, timestampNs: Long): PointerAccelerator.Output {
        val (pitch, yaw) = remapForRotation(wx, wy, wz, displayRotation)
        return process(pitch, yaw, timestampNs)
    }

    /**
     * [pitchRadS] moves vertically; [yawRadS] moves horizontally.
     * Kept directly compatible with existing unit tests.
     */
    fun process(pitchRadS: Float, yawRadS: Float, timestampNs: Long): PointerAccelerator.Output {
        if (!pitchRadS.isFinite() || !yawRadS.isFinite()) return PointerAccelerator.ZERO

        if (isCalibrating) {
            calSumX += pitchRadS
            calSumY += yawRadS
            calRemaining--
            if (calRemaining <= 0) {
                biasX = calSumX / calTotal
                biasY = calSumY / calTotal
                isCalibrating = false
            }
            lastTimestampNs = timestampNs
            return PointerAccelerator.ZERO
        }

        val last = lastTimestampNs
        lastTimestampNs = timestampNs
        if (last < 0) return PointerAccelerator.ZERO
        val dt = ((timestampNs - last) / 1e9f).coerceIn(0f, MAX_DT_S)
        if (dt == 0f) return PointerAccelerator.ZERO

        // Slow automatic bias tracking only when nearly stationary (< 0.025 rad/s).
        if (autoBiasEnabled && abs(pitchRadS - biasX) < STATIONARY_RAD_S && abs(yawRadS - biasY) < STATIONARY_RAD_S) {
            biasX += (pitchRadS - biasX) * AUTO_BIAS_ALPHA
            biasY += (yawRadS - biasY) * AUTO_BIAS_ALPHA
        }

        val corrPitch = pitchRadS - biasX
        val corrYaw = yawRadS - biasY

        val filtPitch: Float
        val filtYaw: Float
        when (filterMode) {
            GyroFilterMode.ONE_EURO -> {
                filtPitch = filterX.filter(corrPitch, dt)
                filtYaw = filterY.filter(corrYaw, dt)
            }
            GyroFilterMode.EMA -> {
                filtPitch = emaX.filter(corrPitch)
                filtYaw = emaY.filter(corrYaw)
            }
            GyroFilterMode.OFF -> {
                filtPitch = corrPitch
                filtYaw = corrYaw
            }
        }

        val scale = COUNTS_PER_RAD * sensitivity * dt
        residualX += -shape(filtYaw) * scale
        residualY += -shape(filtPitch) * scale
        val outX = residualX.toInt()
        val outY = residualY.toInt()
        residualX -= outX
        residualY -= outY
        return if (outX == 0 && outY == 0) PointerAccelerator.ZERO else PointerAccelerator.Output(outX, outY)
    }

    private fun shape(rate: Float): Float {
        val magnitude = abs(rate) - deadZoneRadS.coerceAtLeast(0f)
        if (magnitude <= 0f) return 0f
        val boost = 1f + BOOST * (magnitude / BOOST_FULL_RAD_S).coerceAtMost(1f)
        return sign(rate) * magnitude * boost
    }

    companion object {
        const val DEFAULT_DEAD_ZONE_RAD_S = 0.035f
        const val COUNTS_PER_RAD = 900f
        const val BOOST = 0.8f
        const val BOOST_FULL_RAD_S = 4f
        const val MAX_DT_S = 0.05f
        const val DEFAULT_CALIBRATION_SAMPLES = 40
        private const val STATIONARY_RAD_S = 0.025f
        private const val AUTO_BIAS_ALPHA = 0.008f

        fun remapForRotation(wx: Float, wy: Float, wz: Float, rotation: DisplayRotation): Pair<Float, Float> =
            when (rotation) {
                DisplayRotation.ROTATION_0 -> wx to wz
                DisplayRotation.ROTATION_90 -> -wy to wz
                DisplayRotation.ROTATION_180 -> -wx to wz
                DisplayRotation.ROTATION_270 -> wy to wz
            }
    }
}
