package com.glidovo.remote.core.transport

import com.glidovo.remote.core.bluetooth.BluetoothHidManager
import com.glidovo.remote.core.bluetooth.HidConnectionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Zero-overhead adapter wrapping the existing [BluetoothHidManager] so Bluetooth HID descriptors,
 * QoS, and latency stay completely untouched.
 */
class BluetoothTransport(private val hidManager: BluetoothHidManager) : InputTransport {
    override val mode: ConnectionMode = ConnectionMode.BLUETOOTH

    override val isReady: Boolean
        get() = hidManager.connectionState.value is HidConnectionState.Connected

    private val _metrics = MutableStateFlow(TransportMetrics(activeTransport = ConnectionMode.BLUETOOTH))
    override val metrics: StateFlow<TransportMetrics> = _metrics.asStateFlow()

    override fun sendHidReport(reportId: Byte, data: ByteArray): Boolean =
        hidManager.sendRawReport(reportId, data)

    override fun releaseAll() {
        hidManager.sender.releaseAll()
    }

    fun updateFromState(state: HidConnectionState) {
        _metrics.value = if (state is HidConnectionState.Connected) {
            val prev = _metrics.value
            val since = if (prev.connectedDeviceName == state.deviceName && prev.connectedSinceMs > 0L) {
                prev.connectedSinceMs
            } else {
                System.currentTimeMillis()
            }
            TransportMetrics(
                activeTransport = ConnectionMode.BLUETOOTH,
                connectedDeviceName = state.deviceName,
                connectedEndpoint = state.address,
                connectedSinceMs = since,
                quality = ConnectionQuality.UNKNOWN
            )
        } else {
            TransportMetrics(activeTransport = ConnectionMode.BLUETOOTH)
        }
    }
}
