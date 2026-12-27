package com.glidovo.remote.core.gesture

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Pure, deterministic multi-touch gesture state machine (zero Compose/Android dependencies).
 *
 * Handles:
 * - 1-finger move, tap (instant when `tapToDrag` is off OR `doubleTapWindowMs == 0`),
 *   double-tap, optional long-press, tap-and-drag.
 * - 2-finger tap (right click), axis-locked vertical/horizontal scroll, pinch-to-zoom.
 * - 3-finger tap (middle click) and 4-way swipes.
 * - 4-finger tap and 4-way swipes.
 * - Palm rejection (ignores pointers marked `isPalm = true`).
 * - Strict multi-finger safety: lifting fingers after a 2/3/4-finger gesture NEVER produces
 *   accidental single-finger cursor jumps or clicks.
 */
class GestureEngine(
    private val listener: GestureListener,
    var config: GestureConfig = GestureConfig()
) {
    private var inGesture = false
    private var startTimeMs = 0L
    private var endTimeMs = 0L
    private var endX = 0f
    private var endY = 0f

    private var maxPointers = 0
    private var travelPx = 0f
    private var multiTravelPx = 0f
    private var candidate = false
    private var dragging = false
    private var longPressFired = false
    private var swiped = false
    private var pinchAccumDp = 0f
    private var prevPinchDistPx = -1f
    private var axis = ScrollAxis.UNDECIDED
    private var isScrolling = false
    private var axisProbeX = 0f
    private var axisProbeY = 0f
    private var swipeAccumX = 0f
    private var swipeAccumY = 0f

    // Pending delayed single-tap state (driven by caller calling checkTimers(nowMs))
    private var pendingSingleTapDeadlineMs: Long = -1L
    private var lastTapUpTimeMs: Long = -1L
    private var lastTapX = 0f
    private var lastTapY = 0f

    val hasPendingTap: Boolean get() = pendingSingleTapDeadlineMs >= 0L
    val pendingTapRemainingMs: Long get() = if (pendingSingleTapDeadlineMs < 0L) -1L else (pendingSingleTapDeadlineMs - endTimeMs).coerceAtLeast(0L)

    fun reset() {
        inGesture = false
        maxPointers = 0
        pendingSingleTapDeadlineMs = -1L
        lastTapUpTimeMs = -1L
        dragging = false
        isScrolling = false
        longPressFired = false
        swiped = false
        prevPinchDistPx = -1f
        pinchAccumDp = 0f
        listener.onVisualState(touching = false, scrolling = false, dragging = false)
    }

    /** Flush a pending single tap if its double-tap window has elapsed. */
    fun checkTimers(nowMs: Long) {
        if (pendingSingleTapDeadlineMs in 0..nowMs) {
            pendingSingleTapDeadlineMs = -1L
            listener.onTap(1, 1)
        }
        if (inGesture && config.longPressRightClick && maxPointers == 1 && !dragging && !longPressFired && !candidate) {
            if (travelPx <= config.touchSlopPx && nowMs - startTimeMs >= config.longPressMs) {
                longPressFired = true
                listener.onLongPress()
            }
        }
    }

    /** Processes one pointer frame (non-allocating: callers may pass a reused list/array). */
    fun processFrame(timeMs: Long, samples: List<PointerSample>, count: Int = samples.size) {
        val cfg = config
        val pxPerDp = cfg.pxPerDp.coerceAtLeast(0.5f)
        val slop = cfg.touchSlopPx

        var activeCount = 0
        var firstActiveIdx = -1
        var secondActiveIdx = -1

        for (i in 0 until count) {
            val s = samples[i]
            if (!s.pressed) continue
            if (cfg.palmRejection && s.isPalm) continue
            if (activeCount == 0) firstActiveIdx = i
            else if (activeCount == 1) secondActiveIdx = i
            activeCount++
        }

        if (!inGesture) {
            if (activeCount == 0) return
            val down = samples[firstActiveIdx]
            inGesture = true
            startTimeMs = timeMs
            endTimeMs = timeMs
            endX = down.xPx
            endY = down.yPx
            maxPointers = activeCount
            travelPx = 0f
            multiTravelPx = 0f
            dragging = false
            longPressFired = false
            swiped = false
            axis = ScrollAxis.UNDECIDED
            isScrolling = false
            axisProbeX = 0f
            axisProbeY = 0f
            swipeAccumX = 0f
            swipeAccumY = 0f
            pinchAccumDp = 0f
            prevPinchDistPx = -1f

            val tapDragEnabled = cfg.tapToClick && cfg.tapToDrag && cfg.doubleTapWindowMs > 0L
            candidate = tapDragEnabled &&
                pendingSingleTapDeadlineMs >= 0L &&
                timeMs - lastTapUpTimeMs < cfg.doubleTapWindowMs &&
                hypot(down.xPx - lastTapX, down.yPx - lastTapY) < cfg.doubleTapRadiusDp * pxPerDp

            if (pendingSingleTapDeadlineMs >= 0L) {
                pendingSingleTapDeadlineMs = -1L
                if (!candidate) {
                    listener.onTap(1, 1)
                }
            }

            listener.onPointerDown()
            listener.onVisualState(touching = true, scrolling = false, dragging = false)
            if (activeCount == 1) return
        }

        endTimeMs = maxOf(endTimeMs, timeMs)

        if (activeCount == 0) {
            if (count > 0) {
                endX = samples[0].xPx
                endY = samples[0].yPx
            }
            finishGesture()
            return
        }

        if (activeCount > maxPointers) {
            maxPointers = activeCount
            if (candidate && !dragging) {
                listener.onTap(1, 1)
                candidate = false
            }
            prevPinchDistPx = -1f
            pinchAccumDp = 0f
        }

        when {
            maxPointers == 1 -> {
                val c = samples[firstActiveIdx]
                if (c.prevPressed) {
                    val dx = c.xPx - c.prevXPx
                    val dy = c.yPx - c.prevYPx
                    val d = hypot(dx, dy)
                    travelPx += d
                    if (candidate && !dragging && travelPx > slop) {
                        dragging = true
                        listener.onTapDrag(true)
                        listener.onVisualState(touching = true, scrolling = false, dragging = true)
                    }
                    if (!longPressFired && (dx != 0f || dy != 0f)) {
                        listener.onMove(dx / pxPerDp, dy / pxPerDp, timeMs)
                    }
                }
            }

            maxPointers == 2 -> {
                if (activeCount >= 2 && secondActiveIdx >= 0) {
                    val a = samples[firstActiveIdx]
                    val b = samples[secondActiveIdx]
                    if (a.prevPressed && b.prevPressed) {
                        val dx = ((a.xPx - a.prevXPx) + (b.xPx - b.prevXPx)) * 0.5f
                        val dy = ((a.yPx - a.prevYPx) + (b.yPx - b.prevYPx)) * 0.5f
                        val d = hypot(dx, dy)
                        multiTravelPx += d

                        // Pinch-to-zoom check (runs when enabled and not strongly scrolling)
                        val curDist = hypot(b.xPx - a.xPx, b.yPx - a.yPx)
                        if (cfg.pinchToZoom && prevPinchDistPx >= 0f && !isScrolling) {
                            val distDeltaDp = (curDist - prevPinchDistPx) / pxPerDp
                            pinchAccumDp += distDeltaDp
                            if (abs(pinchAccumDp) >= cfg.pinchStepDp) {
                                val zoomIn = pinchAccumDp > 0f
                                listener.onPinchZoom(zoomIn)
                                pinchAccumDp -= if (zoomIn) cfg.pinchStepDp else -cfg.pinchStepDp
                                // Reset axis probe so zooming doesn't trigger stray scrolling.
                                axisProbeX = 0f
                                axisProbeY = 0f
                                multiTravelPx = 0f
                            }
                        }
                        prevPinchDistPx = curDist

                        if (axis == ScrollAxis.UNDECIDED) {
                            axisProbeX += dx
                            axisProbeY += dy
                            if (multiTravelPx > slop) {
                                axis = when {
                                    abs(axisProbeY) > abs(axisProbeX) * cfg.axisLockRatio -> ScrollAxis.VERTICAL
                                    abs(axisProbeX) > abs(axisProbeY) * cfg.axisLockRatio -> ScrollAxis.HORIZONTAL
                                    else -> ScrollAxis.FREE
                                }
                                isScrolling = true
                                listener.onVisualState(touching = true, scrolling = true, dragging = false)
                                val lx = if (axis == ScrollAxis.VERTICAL) 0f else axisProbeX
                                val ly = if (axis == ScrollAxis.HORIZONTAL) 0f else axisProbeY
                                listener.onScroll(lx / pxPerDp, ly / pxPerDp)
                            }
                        } else {
                            val lx = if (axis == ScrollAxis.VERTICAL) 0f else dx
                            val ly = if (axis == ScrollAxis.HORIZONTAL) 0f else dy
                            if (lx != 0f || ly != 0f) {
                                listener.onScroll(lx / pxPerDp, ly / pxPerDp)
                            }
                        }
                    }
                }
            }

            else -> {
                var sx = 0f
                var sy = 0f
                var movingCount = 0
                for (i in 0 until count) {
                    val s = samples[i]
                    if (s.pressed && !(cfg.palmRejection && s.isPalm) && s.prevPressed) {
                        sx += s.xPx - s.prevXPx
                        sy += s.yPx - s.prevYPx
                        movingCount++
                    }
                }
                if (movingCount > 0 && !swiped) {
                    val dx = sx / movingCount
                    val dy = sy / movingCount
                    multiTravelPx += hypot(dx, dy)
                    swipeAccumX += dx
                    swipeAccumY += dy
                    if (hypot(swipeAccumX, swipeAccumY) > cfg.swipeDistanceDp * pxPerDp) {
                        swiped = true
                        val dir = if (abs(swipeAccumX) > abs(swipeAccumY)) {
                            if (swipeAccumX > 0f) SwipeDirection.RIGHT else SwipeDirection.LEFT
                        } else {
                            if (swipeAccumY > 0f) SwipeDirection.DOWN else SwipeDirection.UP
                        }
                        listener.onMultiSwipe(maxPointers.coerceAtMost(4), dir)
                    }
                }
            }
        }
    }

    private fun finishGesture() {
        val cfg = config
        val duration = endTimeMs - startTimeMs
        val slop = cfg.touchSlopPx
        val finishedPointers = maxPointers
        val wasDragging = dragging
        val wasScrolling = isScrolling
        val wasSwiped = swiped
        val wasLongPress = longPressFired
        val wasCandidate = candidate

        inGesture = false
        dragging = false
        isScrolling = false
        longPressFired = false
        swiped = false
        candidate = false
        prevPinchDistPx = -1f
        pinchAccumDp = 0f
        listener.onVisualState(touching = false, scrolling = false, dragging = false)

        when {
            wasDragging -> listener.onTapDrag(false)
            wasLongPress -> Unit

            finishedPointers == 1 -> {
                val isTap = travelPx <= slop && duration < cfg.tapTimeoutMs
                val tapDragEnabled = cfg.tapToClick && cfg.tapToDrag && cfg.doubleTapWindowMs > 0L
                if (wasCandidate) {
                    listener.onTap(1, if (isTap) 2 else 1)
                } else if (isTap && cfg.tapToClick) {
                    if (tapDragEnabled) {
                        lastTapUpTimeMs = endTimeMs
                        lastTapX = endX
                        lastTapY = endY
                        pendingSingleTapDeadlineMs = endTimeMs + cfg.doubleTapWindowMs
                    } else {
                        listener.onTap(1, 1)
                    }
                }
            }

            finishedPointers == 2 -> {
                if (!wasScrolling && cfg.tapToClick && multiTravelPx <= slop * 1.5f && duration < cfg.multiTapTimeoutMs) {
                    listener.onTap(2, 1)
                }
            }

            else -> {
                if (!wasSwiped && cfg.tapToClick && multiTravelPx <= slop * 2f && duration < cfg.multiTapTimeoutMs) {
                    listener.onTap(finishedPointers.coerceAtMost(4), 1)
                }
            }
        }
    }
}
