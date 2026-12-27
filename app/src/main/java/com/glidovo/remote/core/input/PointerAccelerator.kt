package com.glidovo.remote.core.input

import kotlin.math.exp
import kotlin.math.hypot

/**
 * Glidovo high-performance pointer engine converting finger deltas (dp) to HID mouse counts.
 *
 * Features:
 * - Rate-independent velocity curve (behaves consistently at 60 / 120 / 240 Hz).
 * - Sub-pixel residual accumulation (zero rounding loss on slow movements).
 * - Independent X and Y sensitivity multipliers.
 * - Four [PointerMode] options (`LINEAR`, `ACCELERATED`, `PRECISION`, `HIGH_SPEED`).
 * - Optional speed-adaptive smoothing (`OFF`, `ADAPTIVE_LIGHT`, `ADAPTIVE_SMOOTH`) that dampens
 *   micro-jitter during slow aiming without lagging fast flicks.
 * - Adjustable dead zone + safe rejection of non-finite (`NaN` / `Infinity`) inputs.
 */
class PointerAccelerator {

    data class Output(val dx: Int, val dy: Int)

    /** Convenience symmetric sensitivity; reads X, sets both X and Y. */
    var sensitivity: Float
        get() = sensitivityX
        set(value) {
            sensitivityX = value
            sensitivityY = value
        }

    var sensitivityX: Float = 1f
    var sensitivityY: Float = 1f

    /** 1.0 = off (linear); larger values boost fast flicks harder. */
    var acceleration: Float = 1.25f

    var pointerMode: PointerMode = PointerMode.ACCELERATED
    var smoothingMode: SmoothingMode = SmoothingMode.OFF
    var deadZoneDp: Float = DEFAULT_NOISE_GATE_DP
    var precisionScale: Float = DEFAULT_PRECISION_GAIN

    private var residualX = 0f
    private var residualY = 0f
    private var smoothedSpeed = 0f
    private var smoothedDx = 0f
    private var smoothedDy = 0f
    private var hasSmoothedDelta = false
    private var lastEventMs = -1L

    /** Call on every new touch-down so a new stroke never inherits stale state. */
    fun reset() {
        residualX = 0f
        residualY = 0f
        smoothedSpeed = 0f
        smoothedDx = 0f
        smoothedDy = 0f
        hasSmoothedDelta = false
        lastEventMs = -1L
    }

    fun applyProfile(profile: PerformanceProfile, baseSensitivityX: Float, baseSensitivityY: Float) {
        sensitivityX = baseSensitivityX
        sensitivityY = baseSensitivityY
        acceleration = profile.defaultAcceleration
        precisionScale = profile.precisionScale
        smoothingMode = profile.smoothingMode
        pointerMode = when (profile) {
            PerformanceProfile.PRECISION -> PointerMode.PRECISION
            else -> if (profile.defaultAcceleration <= 1.01f) PointerMode.LINEAR else PointerMode.ACCELERATED
        }
    }

    fun process(dxDp: Float, dyDp: Float, eventTimeMs: Long): Output {
        if (!dxDp.isFinite() || !dyDp.isFinite()) return ZERO

        val dist = hypot(dxDp, dyDp)
        val dtMs = if (lastEventMs < 0) NOMINAL_FRAME_MS else (eventTimeMs - lastEventMs).toFloat()
        lastEventMs = eventTimeMs
        val dt = if (dtMs <= 0f || dtMs > STALE_GAP_MS) NOMINAL_FRAME_MS else dtMs.coerceAtLeast(1f)

        val instantSpeed = dist / dt
        val speedAlpha = 1f - exp(-dt / SPEED_SMOOTHING_TAU_MS)
        smoothedSpeed += (instantSpeed - smoothedSpeed) * speedAlpha

        val gateDp = deadZoneDp.coerceAtLeast(0f)
        if (gateDp > 0f && dist < gateDp && smoothedSpeed < NOISE_GATE_SPEED) {
            return ZERO
        }

        val inX: Float
        val inY: Float
        when (smoothingMode) {
            SmoothingMode.OFF -> {
                inX = dxDp
                inY = dyDp
                hasSmoothedDelta = false
            }
            SmoothingMode.ADAPTIVE_LIGHT, SmoothingMode.ADAPTIVE_SMOOTH -> {
                // Blend faster as finger speed increases so fast flicks incur near-zero lag.
                val baseAlpha = if (smoothingMode == SmoothingMode.ADAPTIVE_LIGHT) 0.68f else 0.48f
                val alpha = lerp(baseAlpha, 1.0f, smoothstep(0.10f, 0.90f, smoothedSpeed))
                if (!hasSmoothedDelta) {
                    smoothedDx = dxDp
                    smoothedDy = dyDp
                    hasSmoothedDelta = true
                } else {
                    smoothedDx += (dxDp - smoothedDx) * alpha
                    smoothedDy += (dyDp - smoothedDy) * alpha
                }
                inX = smoothedDx
                inY = smoothedDy
            }
        }

        val gain = gainFor(smoothedSpeed)
        residualX += inX * BASE_COUNTS_PER_DP * sensitivityX * gain
        residualY += inY * BASE_COUNTS_PER_DP * sensitivityY * gain
        val outX = residualX.toInt()
        val outY = residualY.toInt()
        residualX -= outX
        residualY -= outY
        return if (outX == 0 && outY == 0) ZERO else Output(outX, outY)
    }

    /** Gain as a function of speed in dp/ms. Exposed for tests. */
    fun gainFor(speed: Float): Float = when (pointerMode) {
        PointerMode.LINEAR -> 1f
        PointerMode.PRECISION -> precisionScale.coerceIn(0.25f, 1.0f)
        PointerMode.HIGH_SPEED -> {
            val boostAmount = ((acceleration - 1f) * 4.5f).coerceAtLeast(0.6f)
            HIGH_SPEED_BASE * (1f + boostAmount * smoothstep(0.18f, 1.3f, speed))
        }
        PointerMode.ACCELERATED -> {
            val boostAmount = ((acceleration - 1f) * 3.5f).coerceAtLeast(0f)
            if (boostAmount == 0f) {
                1f
            } else {
                val precision = lerp(precisionScale, 1f, smoothstep(0.02f, 0.20f, speed))
                val boost = 1f + boostAmount * smoothstep(0.25f, 1.6f, speed)
                precision * boost
            }
        }
    }

    companion object {
        const val BASE_COUNTS_PER_DP = 2.0f
        const val DEFAULT_PRECISION_GAIN = 0.72f
        const val DEFAULT_NOISE_GATE_DP = 0.18f
        private const val HIGH_SPEED_BASE = 1.25f
        private const val NOMINAL_FRAME_MS = 8f
        private const val STALE_GAP_MS = 100f
        private const val SPEED_SMOOTHING_TAU_MS = 20f
        private const val NOISE_GATE_SPEED = 0.03f
        val ZERO = Output(0, 0)
    }
}

internal fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

internal fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
