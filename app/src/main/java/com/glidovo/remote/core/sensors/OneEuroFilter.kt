package com.glidovo.remote.core.sensors

import kotlin.math.PI
import kotlin.math.abs

enum class GyroFilterMode(val label: String) {
    ONE_EURO("One Euro"),
    EMA("EMA"),
    OFF("Raw");

    companion object {
        fun fromName(name: String?): GyroFilterMode =
            entries.firstOrNull { it.name == name } ?: ONE_EURO
    }
}

/**
 * Adaptive low-pass filter (Casiez et al., CHI 2012): heavily suppresses hand tremor when moving
 * slowly while ramping cutoff frequency up with angular speed to avoid lag on fast sweeps.
 */
class OneEuroFilter(
    var minCutoff: Float = 1.6f,
    var beta: Float = 0.08f,
    var dCutoff: Float = 1.0f
) {
    private var prevRaw = 0f
    private var prevFiltered = 0f
    private var prevDeriv = 0f
    private var initialized = false

    fun reset() {
        prevRaw = 0f
        prevFiltered = 0f
        prevDeriv = 0f
        initialized = false
    }

    fun filter(value: Float, dtSec: Float): Float {
        if (!value.isFinite() || !dtSec.isFinite() || dtSec <= 0f) return if (initialized) prevFiltered else 0f
        if (!initialized) {
            initialized = true
            prevRaw = value
            prevFiltered = value
            prevDeriv = 0f
            return value
        }
        val dValue = (value - prevRaw) / dtSec
        val aD = smoothingAlpha(dtSec, dCutoff)
        val filteredDeriv = aD * dValue + (1f - aD) * prevDeriv
        prevDeriv = filteredDeriv

        val cutoff = (minCutoff + beta * abs(filteredDeriv)).coerceAtLeast(0.05f)
        val a = smoothingAlpha(dtSec, cutoff)
        val filtered = a * value + (1f - a) * prevFiltered

        prevRaw = value
        prevFiltered = filtered
        return filtered
    }

    private fun smoothingAlpha(dtSec: Float, cutoffHz: Float): Float {
        val tau = 1f / (2f * PI.toFloat() * cutoffHz)
        return 1f / (1f + tau / dtSec)
    }
}

/** Simple Exponential Moving Average filter (lower CPU overhead for Battery Saver mode). */
class EmaFilter(var alpha: Float = 0.35f) {
    private var prev = 0f
    private var initialized = false

    fun reset() {
        prev = 0f
        initialized = false
    }

    fun filter(value: Float): Float {
        if (!value.isFinite()) return if (initialized) prev else 0f
        if (!initialized) {
            initialized = true
            prev = value
            return value
        }
        prev += (value - prev) * alpha.coerceIn(0.05f, 1.0f)
        return prev
    }
}
