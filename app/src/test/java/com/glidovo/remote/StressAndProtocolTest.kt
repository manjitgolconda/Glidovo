package com.glidovo.remote

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.glidovo.remote.core.gesture.GestureConfig
import com.glidovo.remote.core.gesture.GestureEngine
import com.glidovo.remote.core.gesture.GestureListener
import com.glidovo.remote.core.gesture.PointerSample
import com.glidovo.remote.core.gesture.SwipeDirection
import com.glidovo.remote.core.hid.CharToHidMapper
import com.glidovo.remote.core.hid.HidConstants
import com.glidovo.remote.core.hid.HidConsumerKeys
import com.glidovo.remote.core.hid.HidKeyCodes
import com.glidovo.remote.core.hid.HidMouseButtons
import com.glidovo.remote.core.hid.HidReportSender
import com.glidovo.remote.core.hid.HidReports
import com.glidovo.remote.core.input.PerformanceProfile
import com.glidovo.remote.core.input.PointerAccelerator
import com.glidovo.remote.core.performance.PerformanceMetrics
import com.glidovo.remote.core.wifi.SequenceTracker
import com.glidovo.remote.core.wifi.WifiPacket
import com.glidovo.remote.core.wifi.WifiPacketCodec
import com.glidovo.remote.core.wifi.WifiPacketType
import com.glidovo.remote.core.wifi.WifiSessionCipher
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.crypto.AEADBadTagException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StressAndProtocolTest {

    @Test
    fun `stress 10000 movement events across all 4 performance profiles`() {
        for (profile in PerformanceProfile.entries) {
            val metrics = PerformanceMetrics(capacity = 2048)
            val accel = PointerAccelerator().apply { applyProfile(profile, 1.3f, 1.3f) }
            val buf = ByteArray(HidConstants.MOUSE_REPORT_SIZE)
            var reports = 0
            val engine = GestureEngine(
                listener = object : GestureListener {
                    override fun onPointerDown() = accel.reset()
                    override fun onMove(dxDp: Float, dyDp: Float, eventTimeMs: Long) {
                        val t0 = System.nanoTime()
                        val out = accel.process(dxDp, dyDp, eventTimeMs)
                        metrics.recordTouchProcessing(System.nanoTime() - t0)
                        if (out.dx != 0 || out.dy != 0) {
                            val g0 = System.nanoTime()
                            HidReports.encodeMouseInto(buf, 0, out.dx, out.dy, 0, 0)
                            metrics.recordReportGeneration(System.nanoTime() - g0)
                            reports++
                        }
                    }
                    override fun onScroll(dxDp: Float, dyDp: Float) {}
                    override fun onTap(fingers: Int, count: Int) {}
                    override fun onTapDrag(active: Boolean) {}
                    override fun onMultiSwipe(fingers: Int, direction: SwipeDirection) {}
                },
                config = GestureConfig(pxPerDp = 2.625f)
            )
            val samples = arrayListOf(PointerSample(1L, 0f, 0f, 0f, 0f, pressed = true, prevPressed = false))
            engine.processFrame(0L, samples, 1)
            var x = 0f
            var y = 0f
            var t = 0L
            val stepMs = profile.motionIntervalMs.coerceAtLeast(4L)
            repeat(10_000) { i ->
                t += stepMs
                val nx = x + 3.5f
                val ny = y + if (i % 2 == 0) 1.2f else -0.8f
                samples[0] = PointerSample(1L, nx, ny, x, y, pressed = true, prevPressed = true)
                val g0 = System.nanoTime()
                engine.processFrame(t, samples, 1)
                metrics.recordGestureRecognition(System.nanoTime() - g0)
                x = nx
                y = ny
            }
            samples[0] = PointerSample(1L, x, y, x, y, pressed = false, prevPressed = true)
            engine.processFrame(t + stepMs, samples, 1)

            val snap = metrics.snapshot()
            println(
                "STRESS_PROFILE_${profile.name}: " +
                    "TouchP50=${"%.2f".format(snap.touchProcessing.p50Us)}us " +
                    "TouchP95=${"%.2f".format(snap.touchProcessing.p95Us)}us " +
                    "TouchP99=${"%.2f".format(snap.touchProcessing.p99Us)}us " +
                    "GestP95=${"%.2f".format(snap.gestureRecognition.p95Us)}us " +
                    "EncP95=${"%.2f".format(snap.reportGeneration.p95Us)}us " +
                    "Reports=$reports"
            )
            assertEquals(10_000L, snap.inputEventsTotal)
            assertTrue("${profile.name} P95=${snap.touchProcessing.p95Us}us", snap.touchProcessing.p95Us < 5_000.0)
            assertTrue("Expected mouse reports > 0", reports > 0)
        }
    }

    @Test
    fun `stress 1000 click cycles leave zero stuck buttons`() {
        var presses = 0
        var releases = 0
        var lastButtons: Byte = -1
        val sender = HidReportSender(object : HidReportSender.Transport {
            override fun isReady(): Boolean = true
            override fun send(reportId: Byte, data: ByteArray): Boolean {
                if (reportId == HidConstants.REPORT_ID_MOUSE) {
                    val b = data[0]
                    if (b == HidMouseButtons.LEFT) presses++
                    else if (b == HidMouseButtons.NONE && lastButtons == HidMouseButtons.LEFT) releases++
                    lastButtons = b
                }
                return true
            }
        })
        try {
            val looper = shadowOf(sender.txLooper)
            repeat(1_000) {
                sender.click(HidMouseButtons.LEFT.toInt(), 1)
                looper.idleFor(20, TimeUnit.MILLISECONDS)
            }
            looper.idleFor(100, TimeUnit.MILLISECONDS)
            assertEquals("presses", 1_000, presses)
            assertEquals("releases", 1_000, releases)
            assertEquals("final buttons released", HidMouseButtons.NONE, lastButtons)
        } finally {
            sender.shutdown()
        }
    }

    @Test
    fun `stress 100 reconnect cycles release all state cleanly`() {
        val ready = AtomicBoolean(false)
        var releaseMouseCount = 0
        val sender = HidReportSender(object : HidReportSender.Transport {
            override fun isReady(): Boolean = ready.get()
            override fun send(reportId: Byte, data: ByteArray): Boolean {
                if (reportId == HidConstants.REPORT_ID_MOUSE && data[0] == 0.toByte() && data[1] == 0.toByte() && data[2] == 0.toByte()) {
                    releaseMouseCount++
                }
                return true
            }
        })
        try {
            val looper = shadowOf(sender.txLooper)
            repeat(100) {
                ready.set(true)
                sender.setHeldButtons(HidMouseButtons.LEFT.toInt())
                sender.keyDown(HidKeyCodes.MOD_LEFT_CTRL.toInt(), HidKeyCodes.KEY_A)
                sender.move(25, -15)
                looper.idle()
                sender.releaseAll()
                looper.idle()
                ready.set(false)
                sender.move(10, 10)
                looper.idle()
            }
            assertTrue("Expected >=100 clean mouse release reports, got $releaseMouseCount", releaseMouseCount >= 100)
        } finally {
            sender.shutdown()
        }
    }

    @Test
    fun `stress queue pressure bounds bulk ops and keeps urgent lane responsive`() {
        val mouseButtons = ArrayList<Byte>()
        val sender = HidReportSender(object : HidReportSender.Transport {
            override fun isReady(): Boolean = true
            override fun send(reportId: Byte, data: ByteArray): Boolean {
                if (reportId == HidConstants.REPORT_ID_MOUSE) mouseButtons += data[0]
                return true
            }
        })
        try {
            val looper = shadowOf(sender.txLooper)
            val hugeText = "z".repeat(6_000).mapNotNull { CharToHidMapper.mapChar(it) }
            sender.typeKeys(hugeText)
            sender.click(HidMouseButtons.RIGHT.toInt(), 1)
            looper.idleFor(40, TimeUnit.MILLISECONDS)

            val snap = sender.metrics.snapshot()
            assertTrue("Queue depth exceeded bound: ${snap.maxQueueDepth}", snap.maxQueueDepth <= HidReportSender.MAX_BULK_OPS + 16)
            assertTrue("Urgent RIGHT click should fire promptly under queue pressure", mouseButtons.contains(HidMouseButtons.RIGHT))
            sender.cancelTyping()
            looper.idle()
        } finally {
            sender.shutdown()
        }
    }

    @Test
    fun `stress concurrent input transitions settle cleanly to zero`() {
        var finalMouseButtons: Byte = -1
        var finalKbdMod: Byte = -1
        var finalKbdKey: Byte = -1
        val sender = HidReportSender(object : HidReportSender.Transport {
            override fun isReady(): Boolean = true
            override fun send(reportId: Byte, data: ByteArray): Boolean {
                when (reportId) {
                    HidConstants.REPORT_ID_MOUSE -> finalMouseButtons = data[0]
                    HidConstants.REPORT_ID_KEYBOARD -> {
                        finalKbdMod = data[0]
                        finalKbdKey = data[2]
                    }
                }
                return true
            }
        })
        try {
            val looper = shadowOf(sender.txLooper)
            repeat(50) {
                sender.move(12, -8)
                sender.scroll(1, -1)
                sender.setHeldButtons(HidMouseButtons.LEFT.toInt())
                sender.setStickyModifiers(HidKeyCodes.MOD_LEFT_SHIFT.toInt())
                sender.tapKey(0, HidKeyCodes.KEY_C)
                sender.tapConsumer(HidConsumerKeys.VOLUME_UP)
                sender.setHeldButtons(0)
                sender.setStickyModifiers(0)
                looper.idleFor(10, TimeUnit.MILLISECONDS)
            }
            sender.releaseAll()
            looper.idleFor(100, TimeUnit.MILLISECONDS)
            assertEquals(0.toByte(), finalMouseButtons)
            assertEquals(0.toByte(), finalKbdMod)
            assertEquals(0.toByte(), finalKbdKey)
        } finally {
            sender.shutdown()
        }
    }

    @Test
    fun `wifi protocol codec, sequence tracker, and AES-256-GCM cipher verify integrity`() {
        val pkt = WifiPacket(WifiPacketType.MOUSE_MOVE, sequence = 42, timestampUs = 123_456L, payload = byteArrayOf(5, -3, 0, 1))
        val encoded = WifiPacketCodec.encode(pkt)
        val decoded = WifiPacketCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals(WifiPacketType.MOUSE_MOVE, decoded!!.type)
        assertEquals(42, decoded.sequence)
        assertEquals(123_456L, decoded.timestampUs)
        assertArrayEquals(pkt.payload, decoded.payload)

        // Reject malformed magic
        val bad = encoded.copyOf().also { it[0] = 'X'.code.toByte() }
        assertEquals(null, WifiPacketCodec.decode(bad))

        // Sequence tracker
        val seq = SequenceTracker()
        assertTrue(seq.acceptMotion(10))
        assertFalse(seq.acceptMotion(10)) // duplicate
        assertFalse(seq.acceptMotion(9))  // stale
        assertTrue(seq.acceptMotion(11))
        assertTrue(seq.acceptReliable(100))
        assertTrue(seq.acceptReliable(99))  // out-of-order reliable still accepted!
        assertFalse(seq.acceptReliable(100)) // duplicate rejected

        // AES-256-GCM + PBKDF2 roundtrip and tamper rejection
        val salt = ByteArray(16) { it.toByte() }
        val key = WifiSessionCipher.deriveSessionKey("482913", salt)
        val cipher = WifiSessionCipher(key)
        val sealed = cipher.encrypt(encoded)
        assertArrayEquals(encoded, cipher.decrypt(sealed))

        val tampered = sealed.copyOf().also { it[it.size - 1] = (it[it.size - 1].toInt() xor 0xFF).toByte() }
        try {
            cipher.decrypt(tampered)
            fail("Expected AEADBadTagException for tampered ciphertext")
        } catch (_: AEADBadTagException) {
            // Expected
        }
    }

    @Test
    fun `privacy manifest declares only allowlisted permissions and disables cloud backup`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val perms = info.requestedPermissions?.toSet().orEmpty()
        val forbidden = setOf(
            android.Manifest.permission.READ_EXTERNAL_STORAGE,
            android.Manifest.permission.WRITE_EXTERNAL_STORAGE,
            android.Manifest.permission.CAMERA,
            android.Manifest.permission.RECORD_AUDIO,
            android.Manifest.permission.READ_CONTACTS,
            android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
        )
        val violations = perms.intersect(forbidden)
        assertTrue("Forbidden permissions found: $violations", violations.isEmpty())
        val allowBackup = (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_ALLOW_BACKUP) != 0
        assertFalse("Cloud auto-backup must be disabled", allowBackup)
    }
}
