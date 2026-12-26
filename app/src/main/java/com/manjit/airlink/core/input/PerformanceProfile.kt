package com.manjit.airlink.core.input

import com.manjit.airlink.core.sensors.GyroFilterMode

enum class PointerMode(val label: String) {
    LINEAR("Linear"),
    ACCELERATED("Accelerated"),
    PRECISION("Precision"),
    HIGH_SPEED("High Speed")
}

enum class SmoothingMode(val label: String) {
    OFF("Off"),
    ADAPTIVE_LIGHT("Light"),
    ADAPTIVE_SMOOTH("Smooth")
}

/**
 * Four selectable performance profiles balancing responsiveness, precision, and battery usage.
 */
enum class PerformanceProfile(
    val label: String,
    val subtitle: String,
    val motionIntervalMs: Long,
    val defaultAcceleration: Float,
    val precisionScale: Float,
    val smoothingMode: SmoothingMode,
    val gyroFilterMode: GyroFilterMode,
    val gyroSamplingUs: Int
) {
    BALANCED(
        label = "Balanced",
        subtitle = "Everyday smoothness · ~125 Hz",
        motionIntervalMs = 8L,
        defaultAcceleration = 1.25f,
        precisionScale = 0.72f,
        smoothingMode = SmoothingMode.ADAPTIVE_LIGHT,
        gyroFilterMode = GyroFilterMode.ONE_EURO,
        gyroSamplingUs = 10_000
    ),
    ULTRA_RESPONSIVE(
        label = "Ultra",
        subtitle = "Minimum delay · up to 250 Hz",
        motionIntervalMs = 4L,
        defaultAcceleration = 1.15f,
        precisionScale = 0.85f,
        smoothingMode = SmoothingMode.OFF,
        gyroFilterMode = GyroFilterMode.ONE_EURO,
        gyroSamplingUs = 5_000
    ),
    PRECISION(
        label = "Precision",
        subtitle = "Linear fine control · reduced accel",
        motionIntervalMs = 8L,
        defaultAcceleration = 1.0f,
        precisionScale = 0.65f,
        smoothingMode = SmoothingMode.ADAPTIVE_SMOOTH,
        gyroFilterMode = GyroFilterMode.ONE_EURO,
        gyroSamplingUs = 10_000
    ),
    BATTERY_SAVER(
        label = "Battery",
        subtitle = "Lower CPU & radio load · ~62 Hz",
        motionIntervalMs = 16L,
        defaultAcceleration = 1.25f,
        precisionScale = 0.72f,
        smoothingMode = SmoothingMode.OFF,
        gyroFilterMode = GyroFilterMode.EMA,
        gyroSamplingUs = 33_333
    );

    companion object {
        fun fromName(name: String?): PerformanceProfile =
            entries.firstOrNull { it.name == name } ?: BALANCED
    }
}
