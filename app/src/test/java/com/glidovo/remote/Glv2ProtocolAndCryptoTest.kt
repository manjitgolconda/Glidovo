package com.glidovo.remote

import com.glidovo.remote.core.transport.ConnectionManager
import com.glidovo.remote.core.transport.ConnectionMode
import com.glidovo.remote.core.transport.ConnectionQuality
import com.glidovo.remote.core.transport.InputTransport
import com.glidovo.remote.core.transport.NetworkPerformanceMonitor
import com.glidovo.remote.core.transport.TransportMetrics
import com.glidovo.remote.core.wifi.PairingQrPayload
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Glv2ProtocolAndCryptoTest {

    private class FakeTransport(override val mode: ConnectionMode) : InputTransport {
        override var isReady = true
        override val metrics: StateFlow<TransportMetrics> = MutableStateFlow(TransportMetrics(activeTransport = mode))
        var sendCount = 0
        var releaseCount = 0
        override fun sendHidReport(reportId: Byte, data: ByteArray): Boolean {
            sendCount++
            return true
        }
        override fun releaseAll() { releaseCount++ }
    }

    @Test
    fun `ConnectionManager releases held inputs on transport switch and never duplicates`() {
        val bt = FakeTransport(ConnectionMode.BLUETOOTH)
        val wifi = FakeTransport(ConnectionMode.WIFI)
        val cm = ConnectionManager(bt, wifi)

        cm.send(1, ByteArray(5))
        assertEquals(1, bt.sendCount)
        assertEquals(0, wifi.sendCount)

        cm.selectMode(ConnectionMode.WIFI)
        assertEquals(1, bt.releaseCount)

        cm.send(1, ByteArray(5))
        assertEquals(1, bt.sendCount)
        assertEquals(1, wifi.sendCount)

        cm.selectMode(ConnectionMode.HOTSPOT)
        assertEquals(0, wifi.releaseCount) // same underlying WiFi transport
        cm.selectMode(ConnectionMode.BLUETOOTH)
        assertEquals(1, wifi.releaseCount)
    }

    @Test
    fun `NetworkPerformanceMonitor computes real RTT percentiles and packet loss`() {
        val mon = NetworkPerformanceMonitor()
        val empty = mon.snapshot(ConnectionMode.WIFI, "PC", "192.168.1.5:48720", 100L, true)
        assertNull(empty.rttMsMedian)
        assertEquals(ConnectionQuality.UNKNOWN, empty.quality)

        mon.recordRttNanos(4_000_000L)
        mon.recordRttNanos(6_000_000L)
        mon.recordRttNanos(8_000_000L)
        mon.recordUdpStats(received = 99, droppedOrStale = 1)
        val snap = mon.snapshot(ConnectionMode.WIFI, "PC", "192.168.1.5:48720", 100L, true)
        assertEquals(6.0, snap.rttMsMedian!!, 0.01)
        assertEquals(1.0, snap.packetLossPercent!!, 0.01)
        assertEquals(ConnectionQuality.GOOD, snap.quality)
    }

    @Test
    fun `PairingQrPayload validates v2 schema and rejects invalid payloads`() {
        val valid = """{"v":2,"id":"abc","n":"MyPC","os":"Windows","p":48720,"h":["192.168.1.10"],"t":"dG9rZW4=","exp":9999999999}"""
        val parsed = PairingQrPayload.parse(valid)
        assertNotNull(parsed)
        assertEquals("MyPC", parsed!!.serverName)
        assertEquals(48720, parsed.port)

        assertNull(PairingQrPayload.parse("""{"v":1,"id":"abc","p":48720,"h":["1.2.3.4"],"t":"x"}"""))
        assertNull(PairingQrPayload.parse("""{"v":2,"id":"","p":48720,"h":[],"t":""}"""))
        assertNull(PairingQrPayload.parse("not-json"))
    }
}
