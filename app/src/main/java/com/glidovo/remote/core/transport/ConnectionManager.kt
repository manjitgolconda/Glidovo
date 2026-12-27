package com.glidovo.remote.core.transport

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates exclusive routing between [BluetoothTransport] and Wi-Fi / Hotspot [InputTransport].
 * Always calls `releaseAll()` on the previous transport before switching so zero duplicate inputs
 * or stuck keys/buttons can ever occur.
 */
class ConnectionManager(
    private val bluetooth: InputTransport,
    private val wifi: InputTransport
) {
    private val _selectedMode = MutableStateFlow(ConnectionMode.BLUETOOTH)
    val selectedMode: StateFlow<ConnectionMode> = _selectedMode.asStateFlow()

    private var activeTransport: InputTransport = bluetooth

    fun current(): InputTransport = activeTransport

    fun selectMode(mode: ConnectionMode) {
        val next = if (mode == ConnectionMode.BLUETOOTH) bluetooth else wifi
        if (next !== activeTransport) {
            // Release all held inputs on the outgoing transport BEFORE switching
            activeTransport.releaseAll()
            activeTransport = next
        }
        _selectedMode.value = mode
    }

    fun isReady(): Boolean = activeTransport.isReady

    fun send(reportId: Byte, data: ByteArray): Boolean = activeTransport.sendHidReport(reportId, data)

    fun sendUnicodeText(text: String): Boolean = activeTransport.sendUnicodeText(text)

    fun sendSystemAction(action: GlidovoSystemAction): Boolean = activeTransport.sendSystemAction(action)

    fun releaseAll() {
        bluetooth.releaseAll()
        wifi.releaseAll()
    }
}
