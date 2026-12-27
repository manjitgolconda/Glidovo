package com.glidovo.remote.ui.navigation

/** Primary 5-tab bottom navigation on the root screen. */
enum class BottomTab(val label: String) {
    MOUSE("Mouse"),
    KEYBOARD("Keyboard"),
    AIR_MOUSE("Air Mouse"),
    MEDIA("Media"),
    MORE("More")
}

/** Top-level destinations. [depth] drives transition direction. */
enum class AppScreen(val depth: Int) {
    REMOTE(0),
    DEVICES(1),
    WIFI(1),
    SETTINGS(1),
    KEYBOARD(1),
    DIAGNOSTICS(2),
    GESTURES(2),
    SHORTCUTS(2),
    SYSTEM_CONTROLS(2),
    HELP(2),
    ABOUT(2),
    PRIVACY_POLICY(2),
    LEGAL(2)
}
