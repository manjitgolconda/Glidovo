package com.manjit.airlink.core.settings

import com.manjit.airlink.core.input.PerformanceProfile
import com.manjit.airlink.core.input.PointerMode
import com.manjit.airlink.core.input.SmoothingMode
import com.manjit.airlink.core.sensors.AirMouseActivationMode
import com.manjit.airlink.core.sensors.GyroFilterMode

/** Accent colours offered in Settings (ARGB). Default is Nothing-inspired Signal Red. */
enum class AccentColor(val label: String, val argb: Long) {
    SIGNAL_RED("Red", 0xFFFF3131),
    GREEN("Green", 0xFF36E58C),
    CYAN("Cyan", 0xFF22D3EE),
    BLUE("Blue", 0xFF60A5FA),
    VIOLET("Violet", 0xFFA78BFA),
    AMBER("Amber", 0xFFFBBF24);

    companion object {
        fun fromName(name: String?): AccentColor =
            entries.firstOrNull { it.name == name } ?: SIGNAL_RED
    }
}

data class UserSettings(
    val performanceProfile: PerformanceProfile = PerformanceProfile.BALANCED,
    val mouseSensitivity: Float = 1.3f,
    val mouseSensitivityY: Float = 1.3f,
    val independentAxisSensitivity: Boolean = false,
    val accelerationCurve: Float = 1.25f,
    val pointerMode: PointerMode = PointerMode.ACCELERATED,
    val smoothingMode: SmoothingMode = SmoothingMode.ADAPTIVE_LIGHT,
    val deadZoneDp: Float = 0.18f,
    val scrollSensitivity: Float = 1.0f,
    val naturalScroll: Boolean = true,
    val scrollInertia: Boolean = true,
    val tapToClick: Boolean = true,
    val tapToDrag: Boolean = true,
    val doubleTapWindowMs: Long = 160L,
    val longPressMs: Long = 500L,
    val longPressRightClick: Boolean = false,
    val pinchToZoom: Boolean = true,
    val palmRejection: Boolean = true,
    val fourFingerTapAction: ShortcutAction = ShortcutAction.SHOW_DESKTOP,
    val leftHandedMode: Boolean = false,
    val hapticFeedback: Boolean = true,
    val keepScreenOn: Boolean = true,
    val autoReconnect: Boolean = true,
    val stayConnectedInBackground: Boolean = false,
    val landscapeFullKeyboard: Boolean = true,
    val fullKeyboardTouchpad: Boolean = true,
    val showMouseButtons: Boolean = true,
    val showDotGrid: Boolean = true,
    val reducedEffects: Boolean = false,
    val accent: AccentColor = AccentColor.SIGNAL_RED,
    val amoledBlack: Boolean = true,
    val hostOs: HostOs = HostOs.WINDOWS,
    val airMouseSensitivity: Float = 1.0f,
    val gyroDeadZoneRadS: Float = 0.035f,
    val gyroFilterMode: GyroFilterMode = GyroFilterMode.ONE_EURO,
    val airMouseActivationMode: AirMouseActivationMode = AirMouseActivationMode.TOGGLE,
    val snippets: List<String> = emptyList(),
    val customShortcuts: List<CustomShortcut> = emptyList(),
    val onboardingDone: Boolean = false,
    val lastConnectedDeviceAddress: String? = null
)
