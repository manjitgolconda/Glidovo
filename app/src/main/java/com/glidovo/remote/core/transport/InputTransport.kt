package com.glidovo.remote.core.transport

import kotlinx.coroutines.flow.StateFlow

enum class ConnectionQuality(val label: String) {
    UNKNOWN("Measuring…"),
    EXCELLENT("Excellent"),
    GOOD("Good"),
    FAIR("Fair"),
    POOR("Poor")
}

data class TransportMetrics(
    val activeTransport: ConnectionMode = ConnectionMode.BLUETOOTH,
    val connectedDeviceName: String? = null,
    val connectedEndpoint: String? = null,
    val connectedSinceMs: Long = 0L,
    val rttMsMedian: Double? = null,
    val rttMsP95: Double? = null,
    val packetLossPercent: Double? = null,
    val quality: ConnectionQuality = ConnectionQuality.UNKNOWN,
    val udpActive: Boolean = false
)

/** Unified transport contract implemented by Bluetooth HID and GLV2 Wi-Fi / Hotspot transports. */
interface InputTransport {
    val mode: ConnectionMode
    val isReady: Boolean
    val metrics: StateFlow<TransportMetrics>

    /** Sends an encoded HID report (Mouse=1, Keyboard=2, Consumer=3) synchronously on the TX thread. */
    fun sendHidReport(reportId: Byte, data: ByteArray): Boolean

    /** Optional richer actions supported natively over Wi-Fi / Hotspot. */
    fun sendUnicodeText(text: String): Boolean = false
    fun sendSystemAction(action: GlidovoSystemAction): Boolean = false

    /** Immediately releases every held button and key on the host. */
    fun releaseAll()
}
