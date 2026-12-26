package com.manjit.airlink

import com.manjit.airlink.core.gesture.GestureConfig
import com.manjit.airlink.core.gesture.GestureEngine
import com.manjit.airlink.core.gesture.GestureListener
import com.manjit.airlink.core.gesture.PointerSample
import com.manjit.airlink.core.gesture.SwipeDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureEngineTest {

    private class RecordingListener : GestureListener {
        val events = ArrayList<String>()
        var moveCount = 0
        var scrollCount = 0
        var zoomIns = 0
        var zoomOuts = 0

        override fun onPointerDown() { events += "down" }
        override fun onMove(dxDp: Float, dyDp: Float, eventTimeMs: Long) { moveCount++ }
        override fun onScroll(dxDp: Float, dyDp: Float) { scrollCount++ }
        override fun onTap(fingers: Int, count: Int) { events += "tap:$fingers:$count" }
        override fun onLongPress() { events += "longpress" }
        override fun onTapDrag(active: Boolean) { events += "tapdrag:$active" }
        override fun onPinchZoom(zoomIn: Boolean) { if (zoomIn) zoomIns++ else zoomOuts++ }
        override fun onMultiSwipe(fingers: Int, direction: SwipeDirection) { events += "swipe:$fingers:$direction" }
    }

    private fun p(id: Long, x: Float, y: Float, px: Float = x, py: Float = y, pressed: Boolean = true, prev: Boolean = true, palm: Boolean = false) =
        PointerSample(id, x, y, px, py, pressed, prev, palm)

    @Test
    fun `instant single tap fires immediately when tapToDrag is off or doubleTapWindowMs is zero`() {
        val l = RecordingListener()
        val engine = GestureEngine(l, GestureConfig(tapToClick = true, tapToDrag = false, pxPerDp = 2f))
        engine.processFrame(100L, listOf(p(1, 50f, 50f, prev = false)))
        engine.processFrame(160L, listOf(p(1, 52f, 50f, 50f, 50f, pressed = false, prev = true)))
        assertFalse(engine.hasPendingTap)
        assertTrue(l.events.contains("tap:1:1"))
    }

    @Test
    fun `double tap fires count=2 within window`() {
        val l = RecordingListener()
        val engine = GestureEngine(l, GestureConfig(tapToClick = true, tapToDrag = true, doubleTapWindowMs = 200L, pxPerDp = 2f))
        engine.processFrame(100L, listOf(p(1, 50f, 50f, prev = false)))
        engine.processFrame(140L, listOf(p(1, 50f, 50f, pressed = false, prev = true)))
        assertTrue(engine.hasPendingTap)
        engine.processFrame(220L, listOf(p(1, 52f, 52f, prev = false)))
        engine.processFrame(260L, listOf(p(1, 52f, 52f, pressed = false, prev = true)))
        assertTrue(l.events.contains("tap:1:2"))
        assertFalse(l.events.contains("tap:1:1"))
    }

    @Test
    fun `palm touches are ignored completely`() {
        val l = RecordingListener()
        val engine = GestureEngine(l, GestureConfig(palmRejection = true))
        engine.processFrame(100L, listOf(p(1, 50f, 50f, prev = false, palm = true)))
        engine.processFrame(120L, listOf(p(1, 150f, 50f, 50f, 50f, palm = true)))
        engine.processFrame(140L, listOf(p(1, 150f, 50f, pressed = false, prev = true, palm = true)))
        assertEquals(0, l.moveCount)
        assertTrue(l.events.isEmpty())
    }

    @Test
    fun `two-finger gesture lifted partially never generates stray single-finger move or click`() {
        val l = RecordingListener()
        val engine = GestureEngine(l, GestureConfig(tapToClick = true, pxPerDp = 2f))
        engine.processFrame(100L, listOf(p(1, 50f, 50f, prev = false), p(2, 100f, 50f, prev = false)))
        // Lift finger 2, drag finger 1 far away, then lift finger 1.
        engine.processFrame(120L, listOf(p(1, 150f, 150f, 50f, 50f, pressed = true, prev = true)))
        engine.processFrame(140L, listOf(p(1, 150f, 150f, pressed = false, prev = true)))
        assertEquals(0, l.moveCount)
        assertFalse(l.events.contains("tap:1:1"))
        assertTrue(l.events.contains("tap:2:1"))
    }

    @Test
    fun `two-finger pinch spread triggers zoom in`() {
        val l = RecordingListener()
        val engine = GestureEngine(l, GestureConfig(pinchToZoom = true, pinchStepDp = 20f, pxPerDp = 2f))
        engine.processFrame(100L, listOf(p(1, 100f, 100f, prev = false), p(2, 140f, 100f, prev = false)))
        // Prime initial distance (40 px)
        engine.processFrame(108L, listOf(p(1, 100f, 100f, 100f, 100f), p(2, 140f, 100f, 140f, 100f)))
        // Spread outward symmetrically (zero net translation -> 0 scroll, +100px = +50dp pinch)
        engine.processFrame(116L, listOf(p(1, 50f, 100f, 100f, 100f), p(2, 190f, 100f, 140f, 100f)))
        assertTrue("zoomIns=${l.zoomIns}", l.zoomIns >= 1)
        assertEquals(0, l.scrollCount)
    }

    @Test
    fun `three-finger and four-finger swipes emit exact directions`() {
        val l = RecordingListener()
        val engine = GestureEngine(l, GestureConfig(swipeDistanceDp = 40f, pxPerDp = 2f))
        engine.processFrame(
            100L,
            listOf(
                p(1, 100f, 100f, prev = false),
                p(2, 140f, 100f, prev = false),
                p(3, 180f, 100f, prev = false)
            )
        )
        engine.processFrame(
            130L,
            listOf(
                p(1, 100f, 0f, 100f, 100f),
                p(2, 140f, 0f, 140f, 100f),
                p(3, 180f, 0f, 180f, 100f)
            )
        )
        engine.processFrame(150L, listOf(p(1, 100f, 0f, pressed = false)))
        assertTrue(l.events.contains("swipe:3:UP"))

        l.events.clear()
        engine.processFrame(
            200L,
            listOf(
                p(1, 50f, 100f, prev = false),
                p(2, 90f, 100f, prev = false),
                p(3, 130f, 100f, prev = false),
                p(4, 170f, 100f, prev = false)
            )
        )
        engine.processFrame(
            240L,
            listOf(
                p(1, 150f, 100f, 50f, 100f),
                p(2, 190f, 100f, 90f, 100f),
                p(3, 230f, 100f, 130f, 100f),
                p(4, 270f, 100f, 170f, 100f)
            )
        )
        engine.processFrame(260L, listOf(p(1, 150f, 100f, pressed = false)))
        assertTrue(l.events.contains("swipe:4:RIGHT"))
    }
}
