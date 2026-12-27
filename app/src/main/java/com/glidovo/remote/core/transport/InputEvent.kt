package com.glidovo.remote.core.transport

/** Fixed enumerated desktop system actions (no arbitrary remote shell execution). */
enum class GlidovoSystemAction(val code: Byte, val label: String, val requiresConfirmation: Boolean) {
    LOCK(1, "Lock Computer", false),
    SHOW_DESKTOP(2, "Show Desktop", false),
    SWITCH_APP(3, "Switch Apps", false),
    TASK_MANAGER(4, "Task Manager", false),
    SCREENSHOT(5, "Take Screenshot", false),
    SLEEP(6, "Sleep", true),
    RESTART(7, "Restart PC", true),
    SHUTDOWN(8, "Shut Down PC", true);

    companion object {
        fun fromCode(code: Byte): GlidovoSystemAction? = entries.firstOrNull { it.code == code }
    }
}

/** Unified input event model shared across Bluetooth HID and Wi-Fi / Hotspot transports. */
sealed interface InputEvent {
    data class MouseMove(val dx: Int, val dy: Int, val wheel: Int = 0, val pan: Int = 0) : InputEvent
    data class MouseButtons(val buttonMask: Int) : InputEvent
    data class KeyReport(val report8Bytes: ByteArray) : InputEvent
    data class ConsumerKey(val usage: Int) : InputEvent
    data class UnicodeText(val text: String) : InputEvent
    data class SystemAction(val action: GlidovoSystemAction) : InputEvent
    data object ReleaseAll : InputEvent
}
