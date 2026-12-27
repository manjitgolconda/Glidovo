package com.glidovo.remote

import com.glidovo.remote.core.gesture.GestureConfig
import com.glidovo.remote.core.gesture.GestureEngine
import com.glidovo.remote.core.gesture.GestureListener
import com.glidovo.remote.core.gesture.PointerSample
import com.glidovo.remote.core.gesture.SwipeDirection
import com.glidovo.remote.core.hid.CharToHidMapper
import com.glidovo.remote.core.hid.HidConstants
import com.glidovo.remote.core.hid.HidMouseButtons
import com.glidovo.remote.core.hid.HidReportSender
import com.glidovo.remote.core.hid.HidReports
import com.glidovo.remote.core.input.PerformanceProfile
import com.glidovo.remote.core.input.PointerAccelerator
import com.glidovo.remote.core.performance.PerformanceMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HidReportSenderAndBenchmarkTest {

    @Test
    fun `urgent mouse click preempts bulk typing without stuck keys`() {
        val mouseButtonsSeen = ArrayList<Byte>()
        val kbdKeysSeen = ArrayList<Byte>()
        val sender = HidReportSender(object : HidReportSender.Transport {
            override fun isReady(): Boolean = true
            override fun send(reportId: Byte, data: ByteArray): Boolean {
                when (reportId) {
                    HidConstants.REPORT_ID_MOUSE -> mouseButtonsSeen += data[0]
                    HidConstants.REPORT_ID_KEYBOARD -> kbdKeysSeen += data[2]
                }
                return true
            }
        })
        try {
            val looper = shadowOf(sender.txLooper)
            val longText = "a".repeat(80).mapNotNull { CharToHidMapper.mapChar(it) }
            sender.typeKeys(longText)
            // Advance 14 ms: first bulk key-down has fired, key-up is scheduled now.
            looper.idleFor(14, TimeUnit.MILLISECONDS)
            val kbdEventsBeforeClick = kbdKeysSeen.size
            assertTrue("Expected at least 1 bulk keystroke sent", kbdEventsBeforeClick >= 1)

            // Queue urgent LEFT click while ~79 chars remain in bulkOps.
            sender.click(HidMouseButtons.LEFT.toInt(), 1)
            looper.idleFor(20, TimeUnit.MILLISECONDS)

            // Verify: (a) the active bulk key completed its key-up BEFORE the click,
            //         (b) LEFT click preempted the remaining ~79 chars immediately!
            assertTrue(
                "Expected LEFT button down report preempting bulk typing, seen=$mouseButtonsSeen",
                mouseButtonsSeen.contains(HidMouseButtons.LEFT)
            )
            assertTrue(
                "Expected click to preempt before all 80 chars (sent ${kbdKeysSeen.size / 2} keystrokes)",
                kbdKeysSeen.size < 20
            )
            // Verify no bulk key was left stuck down when preempted.
            val lastKbdBeforeOrDuring = kbdKeysSeen.last()
            assertEquals("No key should remain held after preemption", 0.toByte(), lastKbdBeforeOrDuring)
            sender.cancelTyping()
            looper.idle()
        } finally {
            sender.shutdown()
        }
    }

    @Test
    fun `10000 simulated touch frames run smoothly with sub-5ms P95 app processing`() {
        val metrics = PerformanceMetrics(capacity = 2048)
        val accelerator = PointerAccelerator().apply {
            applyProfile(PerformanceProfile.ULTRA_RESPONSIVE, 1.3f, 1.3f)
        }
        val mouseReports = AtomicInteger(0)
        val reportBuf = ByteArray(HidConstants.MOUSE_REPORT_SIZE)

        val engine = GestureEngine(
            listener = object : GestureListener {
                override fun onPointerDown() = accelerator.reset()
                override fun onMove(dxDp: Float, dyDp: Float, eventTimeMs: Long) {
                    val t0 = System.nanoTime()
                    val out = accelerator.process(dxDp, dyDp, eventTimeMs)
                    metrics.recordTouchProcessing(System.nanoTime() - t0)
                    if (out.dx != 0 || out.dy != 0) {
                        val g0 = System.nanoTime()
                        HidReports.encodeMouseInto(reportBuf, 0, out.dx, out.dy, 0, 0)
                        metrics.recordReportGeneration(System.nanoTime() - g0)
                        mouseReports.incrementAndGet()
                    }
                }
                override fun onScroll(dxDp: Float, dyDp: Float) {}
                override fun onTap(fingers: Int, count: Int) {}
                override fun onTapDrag(active: Boolean) {}
                override fun onMultiSwipe(fingers: Int, direction: SwipeDirection) {}
            },
            config = GestureConfig(pxPerDp = 2.625f)
        )

        val samples = ArrayList<PointerSample>(1)
        samples.add(PointerSample(1L, 0f, 0f, 0f, 0f, pressed = true, prevPressed = false))
        engine.processFrame(0L, samples, 1)

        var x = 0f
        var y = 0f
        var t = 0L
        repeat(10_000) { i ->
            t += 4L
            val nx = x + 3.2f
            val ny = y + if (i % 3 == 0) 1.5f else -0.5f
            samples[0] = PointerSample(1L, nx, ny, x, y, pressed = true, prevPressed = true)
            val g0 = System.nanoTime()
            engine.processFrame(t, samples, 1)
            metrics.recordGestureRecognition(System.nanoTime() - g0)
            x = nx
            y = ny
        }
        samples[0] = PointerSample(1L, x, y, x, y, pressed = false, prevPressed = true)
        engine.processFrame(t + 4L, samples, 1)

        val snap = metrics.snapshot()
        println("HOST_JVM_SIM_10K_FRAMES:")
        println("  Touch+Accel  P50=${"%.2f".format(snap.touchProcessing.p50Us)}us P95=${"%.2f".format(snap.touchProcessing.p95Us)}us P99=${"%.2f".format(snap.touchProcessing.p99Us)}us")
        println("  Gesture      P50=${"%.2f".format(snap.gestureRecognition.p50Us)}us P95=${"%.2f".format(snap.gestureRecognition.p95Us)}us P99=${"%.2f".format(snap.gestureRecognition.p99Us)}us")
        println("  ReportEncode P50=${"%.2f".format(snap.reportGeneration.p50Us)}us P95=${"%.2f".format(snap.reportGeneration.p95Us)}us P99=${"%.2f".format(snap.reportGeneration.p99Us)}us")
        println("  TotalMouseReports=${mouseReports.get()} InputEvents=${snap.inputEventsTotal}")

        assertEquals(10_000L, snap.inputEventsTotal)
        assertTrue("Expected P95 touch processing < 5000 us, got ${snap.touchProcessing.p95Us} us", snap.touchProcessing.p95Us < 5_000.0)
    }
}
