package com.glidovo.remote.features.airmouse

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.view.Display
import android.view.Surface
import com.glidovo.remote.core.sensors.DisplayRotation
import com.glidovo.remote.core.sensors.GyroFilterMode
import com.glidovo.remote.core.sensors.GyroPointer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Owns gyroscope listener registration on a dedicated background thread (`glidovo-gyro`) so
 * air mouse sensor events never add load to the Compose main thread.
 * Stops the thread completely whenever air mouse mode is inactive.
 */
class AirMouseController(
    context: Context,
    private val onMove: (dx: Int, dy: Int) -> Unit
) {
    private val sensorManager = context.getSystemService(SensorManager::class.java)
    private val displayManager = context.getSystemService(DisplayManager::class.java)
    private val gyroscope: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    val pointer = GyroPointer()
    val isAvailable: Boolean = gyroscope != null

    private val _isActive = MutableStateFlow(false)
    val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

    private val _isCalibrating = MutableStateFlow(false)
    val isCalibrating: StateFlow<Boolean> = _isCalibrating.asStateFlow()

    private val _lowAccuracy = MutableStateFlow(false)
    val lowAccuracy: StateFlow<Boolean> = _lowAccuracy.asStateFlow()

    @Volatile private var samplingPeriodUs: Int = 10_000
    private var sensorThread: HandlerThread? = null

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val wasCalibrating = pointer.isCalibrating
            val out = pointer.processRaw(event.values[0], event.values[1], event.values[2], event.timestamp)
            if (wasCalibrating != pointer.isCalibrating) {
                _isCalibrating.value = pointer.isCalibrating
            }
            if (out.dx != 0 || out.dy != 0) {
                onMove(out.dx, out.dy)
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
            _lowAccuracy.value = accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE ||
                accuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW
        }
    }

    fun configure(sensitivity: Float, deadZoneRadS: Float, filterMode: GyroFilterMode, samplingUs: Int) {
        pointer.sensitivity = sensitivity
        pointer.deadZoneRadS = deadZoneRadS
        pointer.filterMode = filterMode
        samplingPeriodUs = samplingUs
    }

    fun setActive(active: Boolean): Boolean {
        val sensor = gyroscope ?: return false
        if (_isActive.value == active) return active
        if (active) {
            pointer.displayRotation = currentDisplayRotation()
            pointer.reset()
            val thread = HandlerThread("glidovo-gyro", Process.THREAD_PRIORITY_MORE_FAVORABLE).apply { start() }
            sensorThread = thread
            val handler = Handler(thread.looper)
            sensorManager?.registerListener(listener, sensor, samplingPeriodUs, handler)
            _isActive.value = true
        } else {
            stopInternal()
        }
        return _isActive.value
    }

    fun recenter() {
        pointer.displayRotation = currentDisplayRotation()
        pointer.recenter()
    }

    fun calibrate() {
        pointer.startCalibration()
        _isCalibrating.value = true
    }

    fun stop() {
        stopInternal()
    }

    private fun stopInternal() {
        sensorManager?.unregisterListener(listener)
        sensorThread?.quitSafely()
        sensorThread = null
        _isActive.value = false
        _isCalibrating.value = false
        _lowAccuracy.value = false
    }

    private fun currentDisplayRotation(): DisplayRotation {
        val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        return when (rotation) {
            Surface.ROTATION_90 -> DisplayRotation.ROTATION_90
            Surface.ROTATION_180 -> DisplayRotation.ROTATION_180
            Surface.ROTATION_270 -> DisplayRotation.ROTATION_270
            else -> DisplayRotation.ROTATION_0
        }
    }
}
