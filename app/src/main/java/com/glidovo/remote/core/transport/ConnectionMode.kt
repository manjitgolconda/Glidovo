package com.glidovo.remote.core.transport

/** Three user-selectable Glidovo connection modes. */
enum class ConnectionMode(val label: String, val subtitle: String) {
    BLUETOOTH("Bluetooth", "Direct HID connectivity — no desktop app required"),
    WIFI("Wi-Fi", "High-performance local-network control via Desktop Receiver"),
    HOTSPOT("Hotspot", "Direct connectivity without an external router");

    companion object {
        fun fromName(name: String?): ConnectionMode =
            entries.firstOrNull { it.name == name } ?: BLUETOOTH
    }
}
