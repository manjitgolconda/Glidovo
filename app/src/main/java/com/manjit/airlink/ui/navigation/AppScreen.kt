package com.manjit.airlink.ui.navigation

/** Top-level destinations. [depth] drives transition direction. */
enum class AppScreen(val depth: Int) {
    REMOTE(0),
    DEVICES(1),
    SETTINGS(1),
    MEDIA(1),
    KEYBOARD(1),
    DIAGNOSTICS(2),
    HELP(2)
}
