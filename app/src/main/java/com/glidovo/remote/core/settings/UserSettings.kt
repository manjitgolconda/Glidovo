package com.glidovo.remote.core.settings

import com.glidovo.remote.core.input.PerformanceProfile
import com.glidovo.remote.core.input.PointerMode
import com.glidovo.remote.core.input.SmoothingMode
import com.glidovo.remote.core.sensors.AirMouseActivationMode
import com.glidovo.remote.core.sensors.GyroFilterMode
import com.glidovo.remote.core.transport.ConnectionMode

/** Accent colours offered in Settings (ARGB). Centered on Signal Red & White for AMOLED Black. */
enum class AccentColor(val label: String, val argb: Long) {
    SIGNAL_RED("Signal Red", 0xFFFF3131),
    CRIMSON("Crimson", 0xFFD90429),
    PURE_WHITE("Pure White", 0xFFFFFFFF),
    CORAL_RED("Coral Red", 0xFFFF5A5F),
    SILVER("Silver", 0xFFD4D4D4),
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
    val lastConnectedDeviceAddress: String? = null,
    val preferredConnectionMode: ConnectionMode = ConnectionMode.BLUETOOTH,
    val dismissedUpdateTag: String? = null,
    val lastUpdateCheckMs: Long = 0L
)
