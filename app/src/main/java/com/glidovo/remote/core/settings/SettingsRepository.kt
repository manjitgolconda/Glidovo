package com.glidovo.remote.core.settings

import android.content.Context
import android.content.SharedPreferences
import com.glidovo.remote.core.input.PerformanceProfile
import com.glidovo.remote.core.input.PointerMode
import com.glidovo.remote.core.input.SmoothingMode
import com.glidovo.remote.core.sensors.AirMouseActivationMode
import com.glidovo.remote.core.sensors.GyroFilterMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class SettingsRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val legacyPrefsChain: List<SharedPreferences> =
        LEGACY_PREFS_NAMES.map { context.getSharedPreferences(it, Context.MODE_PRIVATE) }

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<UserSettings> = _settings.asStateFlow()

    private fun loadSettings(): UserSettings {
        val src = if (prefs.all.isNotEmpty()) prefs else legacyPrefsChain.firstOrNull { it.all.isNotEmpty() } ?: prefs
        val d = UserSettings()
        var smoothing = SmoothingMode.entries.firstOrNull { it.name == src.getString(KEY_SMOOTHING_MODE, null) } ?: d.smoothingMode
        if (!prefs.getBoolean(KEY_CURSOR_SMOOTHING_MIGRATED_V120, false)) {
            if (smoothing == SmoothingMode.ADAPTIVE_LIGHT) {
                smoothing = SmoothingMode.OFF
            }
            prefs.edit()
                .putString(KEY_SMOOTHING_MODE, smoothing.name)
                .putBoolean(KEY_CURSOR_SMOOTHING_MIGRATED_V120, true)
                .apply()
        }
        return UserSettings(
            performanceProfile = PerformanceProfile.fromName(src.getString(KEY_PROFILE, null)),
            mouseSensitivity = src.getFloat(KEY_MOUSE_SENSITIVITY, d.mouseSensitivity),
            mouseSensitivityY = src.getFloat(KEY_MOUSE_SENSITIVITY_Y, d.mouseSensitivityY),
            independentAxisSensitivity = src.getBoolean(KEY_INDEP_AXIS, d.independentAxisSensitivity),
            accelerationCurve = src.getFloat(KEY_ACCELERATION, d.accelerationCurve),
            pointerMode = PointerMode.entries.firstOrNull { it.name == src.getString(KEY_POINTER_MODE, null) } ?: d.pointerMode,
            smoothingMode = smoothing,
            deadZoneDp = src.getFloat(KEY_DEAD_ZONE_DP, d.deadZoneDp),
            scrollSensitivity = src.getFloat(KEY_SCROLL_SENSITIVITY, d.scrollSensitivity),
            naturalScroll = src.getBoolean(KEY_NATURAL_SCROLL, d.naturalScroll),
            scrollInertia = src.getBoolean(KEY_SCROLL_INERTIA, d.scrollInertia),
            tapToClick = src.getBoolean(KEY_TAP_TO_CLICK, d.tapToClick),
            tapToDrag = src.getBoolean(KEY_TAP_TO_DRAG, d.tapToDrag),
            doubleTapWindowMs = src.getLong(KEY_DOUBLE_TAP_MS, d.doubleTapWindowMs),
            longPressMs = src.getLong(KEY_LONG_PRESS_MS, d.longPressMs),
            longPressRightClick = src.getBoolean(KEY_LONG_PRESS_RIGHT, d.longPressRightClick),
            pinchToZoom = src.getBoolean(KEY_PINCH_ZOOM, d.pinchToZoom),
            palmRejection = src.getBoolean(KEY_PALM_REJECTION, d.palmRejection),
            fourFingerTapAction = ShortcutAction.fromName(src.getString(KEY_FOUR_FINGER_TAP, null)),
            leftHandedMode = src.getBoolean(KEY_LEFT_HANDED, d.leftHandedMode),
            hapticFeedback = src.getBoolean(KEY_HAPTIC, d.hapticFeedback),
            keepScreenOn = src.getBoolean(KEY_KEEP_SCREEN_ON, d.keepScreenOn),
            autoReconnect = src.getBoolean(KEY_AUTO_RECONNECT, d.autoReconnect),
            stayConnectedInBackground = src.getBoolean(KEY_STAY_CONNECTED, d.stayConnectedInBackground),
            landscapeFullKeyboard = src.getBoolean(KEY_LANDSCAPE_KEYBOARD, d.landscapeFullKeyboard),
            fullKeyboardTouchpad = src.getBoolean(KEY_KEYBOARD_TOUCHPAD, d.fullKeyboardTouchpad),
            showMouseButtons = src.getBoolean(KEY_SHOW_MOUSE_BUTTONS, d.showMouseButtons),
            showDotGrid = src.getBoolean(KEY_SHOW_DOT_GRID, d.showDotGrid),
            reducedEffects = src.getBoolean(KEY_REDUCED_EFFECTS, d.reducedEffects),
            accent = AccentColor.fromName(src.getString(KEY_ACCENT, null)),
            amoledBlack = src.getBoolean(KEY_AMOLED, d.amoledBlack),
            hostOs = HostOs.fromName(src.getString(KEY_HOST_OS, null)),
            airMouseSensitivity = src.getFloat(KEY_AIR_MOUSE_SENSITIVITY, d.airMouseSensitivity),
            gyroDeadZoneRadS = src.getFloat(KEY_GYRO_DEAD_ZONE, d.gyroDeadZoneRadS),
            gyroFilterMode = GyroFilterMode.fromName(src.getString(KEY_GYRO_FILTER, null)),
            airMouseActivationMode = AirMouseActivationMode.fromName(src.getString(KEY_AIR_ACTIVATION, null)),
            snippets = decodeSnippets(src.getString(KEY_SNIPPETS, null)),
            customShortcuts = decodeCustomShortcuts(src.getString(KEY_CUSTOM_SHORTCUTS, null)),
            onboardingDone = src.getBoolean(KEY_ONBOARDING_DONE, d.onboardingDone),
            lastConnectedDeviceAddress = src.getString(KEY_LAST_DEVICE, null),
            dismissedUpdateTag = src.getString(KEY_DISMISSED_UPDATE_TAG, null),
            lastUpdateCheckMs = src.getLong(KEY_LAST_UPDATE_CHECK_MS, d.lastUpdateCheckMs)
        )
    }

    fun updateSettings(newSettings: UserSettings) {
        if (newSettings == _settings.value) return
        prefs.edit().apply {
            putString(KEY_PROFILE, newSettings.performanceProfile.name)
            putFloat(KEY_MOUSE_SENSITIVITY, newSettings.mouseSensitivity)
            putFloat(KEY_MOUSE_SENSITIVITY_Y, newSettings.mouseSensitivityY)
            putBoolean(KEY_INDEP_AXIS, newSettings.independentAxisSensitivity)
            putFloat(KEY_ACCELERATION, newSettings.accelerationCurve)
            putString(KEY_POINTER_MODE, newSettings.pointerMode.name)
            putString(KEY_SMOOTHING_MODE, newSettings.smoothingMode.name)
            putFloat(KEY_DEAD_ZONE_DP, newSettings.deadZoneDp)
            putFloat(KEY_SCROLL_SENSITIVITY, newSettings.scrollSensitivity)
            putBoolean(KEY_NATURAL_SCROLL, newSettings.naturalScroll)
            putBoolean(KEY_SCROLL_INERTIA, newSettings.scrollInertia)
            putBoolean(KEY_TAP_TO_CLICK, newSettings.tapToClick)
            putBoolean(KEY_TAP_TO_DRAG, newSettings.tapToDrag)
            putLong(KEY_DOUBLE_TAP_MS, newSettings.doubleTapWindowMs)
            putLong(KEY_LONG_PRESS_MS, newSettings.longPressMs)
            putBoolean(KEY_LONG_PRESS_RIGHT, newSettings.longPressRightClick)
            putBoolean(KEY_PINCH_ZOOM, newSettings.pinchToZoom)
            putBoolean(KEY_PALM_REJECTION, newSettings.palmRejection)
            putString(KEY_FOUR_FINGER_TAP, newSettings.fourFingerTapAction.name)
            putBoolean(KEY_LEFT_HANDED, newSettings.leftHandedMode)
            putBoolean(KEY_HAPTIC, newSettings.hapticFeedback)
            putBoolean(KEY_KEEP_SCREEN_ON, newSettings.keepScreenOn)
            putBoolean(KEY_AUTO_RECONNECT, newSettings.autoReconnect)
            putBoolean(KEY_STAY_CONNECTED, newSettings.stayConnectedInBackground)
            putBoolean(KEY_LANDSCAPE_KEYBOARD, newSettings.landscapeFullKeyboard)
            putBoolean(KEY_KEYBOARD_TOUCHPAD, newSettings.fullKeyboardTouchpad)
            putBoolean(KEY_SHOW_MOUSE_BUTTONS, newSettings.showMouseButtons)
            putBoolean(KEY_SHOW_DOT_GRID, newSettings.showDotGrid)
            putBoolean(KEY_REDUCED_EFFECTS, newSettings.reducedEffects)
            putString(KEY_ACCENT, newSettings.accent.name)
            putBoolean(KEY_AMOLED, newSettings.amoledBlack)
            putString(KEY_HOST_OS, newSettings.hostOs.name)
            putFloat(KEY_AIR_MOUSE_SENSITIVITY, newSettings.airMouseSensitivity)
            putFloat(KEY_GYRO_DEAD_ZONE, newSettings.gyroDeadZoneRadS)
            putString(KEY_GYRO_FILTER, newSettings.gyroFilterMode.name)
            putString(KEY_AIR_ACTIVATION, newSettings.airMouseActivationMode.name)
            putString(KEY_SNIPPETS, JSONArray(newSettings.snippets).toString())
            putString(KEY_CUSTOM_SHORTCUTS, encodeCustomShortcuts(newSettings.customShortcuts))
            putBoolean(KEY_ONBOARDING_DONE, newSettings.onboardingDone)
            putString(KEY_LAST_DEVICE, newSettings.lastConnectedDeviceAddress)
            putString(KEY_DISMISSED_UPDATE_TAG, newSettings.dismissedUpdateTag)
            putLong(KEY_LAST_UPDATE_CHECK_MS, newSettings.lastUpdateCheckMs)
            apply()
        }
        _settings.value = newSettings
    }

    fun setLastConnectedDevice(address: String) {
        if (_settings.value.lastConnectedDeviceAddress == address) return
        updateSettings(_settings.value.copy(lastConnectedDeviceAddress = address))
    }

    fun resetToDefaults() {
        val current = _settings.value
        updateSettings(
            UserSettings(
                snippets = current.snippets,
                customShortcuts = current.customShortcuts,
                onboardingDone = current.onboardingDone,
                lastConnectedDeviceAddress = current.lastConnectedDeviceAddress
            )
        )
    }

    private fun decodeSnippets(json: String?): List<String> {
        if (json.isNullOrEmpty()) return emptyList()
        return try {
            val array = JSONArray(json)
            List(array.length()) { array.getString(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeCustomShortcuts(list: List<CustomShortcut>): String {
        val array = JSONArray()
        for (item in list) {
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("label", item.label)
                    put("modifiers", item.modifiers)
                    put("keyCode", item.keyCode.toInt())
                }
            )
        }
        return array.toString()
    }

    private fun decodeCustomShortcuts(json: String?): List<CustomShortcut> {
        if (json.isNullOrEmpty()) return emptyList()
        return try {
            val array = JSONArray(json)
            List(array.length()) { i ->
                val obj = array.getJSONObject(i)
                CustomShortcut(
                    id = obj.getString("id"),
                    label = obj.getString("label"),
                    modifiers = obj.getInt("modifiers"),
                    keyCode = obj.getInt("keyCode").toByte()
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        private const val PREFS_NAME = "glidovo_prefs"
        private val LEGACY_PREFS_NAMES = listOf("glidovo_mg_prefs", "airlink_prefs", "hid_remote_prefs")
        private const val KEY_PROFILE = "performance_profile"
        private const val KEY_MOUSE_SENSITIVITY = "mouse_sensitivity"
        private const val KEY_MOUSE_SENSITIVITY_Y = "mouse_sensitivity_y"
        private const val KEY_INDEP_AXIS = "independent_axis_sensitivity"
        private const val KEY_ACCELERATION = "mouse_acceleration"
        private const val KEY_POINTER_MODE = "pointer_mode"
        private const val KEY_SMOOTHING_MODE = "smoothing_mode"
        private const val KEY_DEAD_ZONE_DP = "dead_zone_dp"
        private const val KEY_SCROLL_SENSITIVITY = "scroll_sensitivity"
        private const val KEY_NATURAL_SCROLL = "natural_scroll"
        private const val KEY_SCROLL_INERTIA = "scroll_inertia"
        private const val KEY_TAP_TO_CLICK = "tap_to_click"
        private const val KEY_TAP_TO_DRAG = "tap_to_drag"
        private const val KEY_DOUBLE_TAP_MS = "double_tap_window_ms"
        private const val KEY_LONG_PRESS_MS = "long_press_ms"
        private const val KEY_LONG_PRESS_RIGHT = "long_press_right_click"
        private const val KEY_PINCH_ZOOM = "pinch_to_zoom"
        private const val KEY_PALM_REJECTION = "palm_rejection"
        private const val KEY_FOUR_FINGER_TAP = "four_finger_tap_action"
        private const val KEY_LEFT_HANDED = "left_handed"
        private const val KEY_HAPTIC = "haptic_feedback"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_AUTO_RECONNECT = "auto_reconnect"
        private const val KEY_STAY_CONNECTED = "stay_connected_background"
        private const val KEY_LANDSCAPE_KEYBOARD = "landscape_full_keyboard"
        private const val KEY_KEYBOARD_TOUCHPAD = "full_keyboard_touchpad"
        private const val KEY_SHOW_MOUSE_BUTTONS = "show_mouse_buttons"
        private const val KEY_SHOW_DOT_GRID = "show_dot_grid"
        private const val KEY_REDUCED_EFFECTS = "reduced_effects"
        private const val KEY_ACCENT = "accent_color"
        private const val KEY_AMOLED = "amoled_black"
        private const val KEY_HOST_OS = "host_os"
        private const val KEY_LAST_DEVICE = "last_device_address"
        private const val KEY_AIR_MOUSE_SENSITIVITY = "air_mouse_sensitivity"
        private const val KEY_GYRO_DEAD_ZONE = "gyro_dead_zone_rad_s"
        private const val KEY_GYRO_FILTER = "gyro_filter_mode"
        private const val KEY_AIR_ACTIVATION = "air_mouse_activation_mode"
        private const val KEY_SNIPPETS = "snippets"
        private const val KEY_CUSTOM_SHORTCUTS = "custom_shortcuts"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_DISMISSED_UPDATE_TAG = "dismissed_update_tag"
        private const val KEY_LAST_UPDATE_CHECK_MS = "last_update_check_ms"
        private const val KEY_CURSOR_SMOOTHING_MIGRATED_V120 = "cursor_smoothing_migrated_v120"
    }
}
