package com.glidovo.remote.core.transport

import kotlin.math.roundToInt

/**
 * Tracks real measured local-network RTT samples (monotonic `System.nanoTime()`) and packet-loss
 * counters from heartbeat responses. Never produces fabricated latency figures.
 */
class NetworkPerformanceMonitor(private val windowSize: Int = 64) {
    private val rttMs = DoubleArray(windowSize)
    private var writeIdx = 0
    private var count = 0
    private var lastUdpReceived = 0L
    private var lastUdpDropped = 0L

    @Synchronized
    fun recordRttNanos(rttNanos: Long) {
        if (rttNanos < 0L) return
        rttMs[writeIdx] = rttNanos / 1_000_000.0
        writeIdx = (writeIdx + 1) % windowSize
        if (count < windowSize) count++
    }

    @Synchronized
    fun recordUdpStats(received: Long, droppedOrStale: Long) {
        lastUdpReceived = received.coerceAtLeast(0L)
        lastUdpDropped = droppedOrStale.coerceAtLeast(0L)
    }

    @Synchronized
    fun reset() {
        writeIdx = 0
        count = 0
        lastUdpReceived = 0L
        lastUdpDropped = 0L
    }

    @Synchronized
    fun snapshot(
        mode: ConnectionMode,
        deviceName: String?,
        endpoint: String?,
        connectedSinceMs: Long,
        udpActive: Boolean
    ): TransportMetrics {
        if (count == 0) {
            return TransportMetrics(
                activeTransport = mode,
                connectedDeviceName = deviceName,
                connectedEndpoint = endpoint,
                connectedSinceMs = connectedSinceMs,
                udpActive = udpActive
            )
        }
        val sorted = rttMs.copyOf(count).also { it.sort() }
        val median = sorted[count / 2]
        val p95 = sorted[((count - 1) * 0.95).roundToInt().coerceIn(0, count - 1)]
        val total = lastUdpReceived + lastUdpDropped
        val lossPct = if (total > 0) (lastUdpDropped.toDouble() / total.toDouble()) * 100.0 else null
        val quality = when {
            median < 12.0 && (lossPct == null || lossPct < 1.0) -> ConnectionQuality.EXCELLENT
            median < 30.0 && (lossPct == null || lossPct < 3.0) -> ConnectionQuality.GOOD
            median < 70.0 && (lossPct == null || lossPct < 8.0) -> ConnectionQuality.FAIR
            else -> ConnectionQuality.POOR
        }
        return TransportMetrics(
            activeTransport = mode,
            connectedDeviceName = deviceName,
            connectedEndpoint = endpoint,
            connectedSinceMs = connectedSinceMs,
            rttMsMedian = median,
            rttMsP95 = p95,
            packetLossPercent = lossPct,
            quality = quality,
            udpActive = udpActive
        )
    }
}
