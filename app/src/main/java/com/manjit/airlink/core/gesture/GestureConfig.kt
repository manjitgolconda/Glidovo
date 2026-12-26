package com.manjit.airlink.core.gesture

enum class SwipeDirection { UP, DOWN, LEFT, RIGHT }

enum class ScrollAxis { UNDECIDED, FREE, VERTICAL, HORIZONTAL }

data class GestureConfig(
    val tapToClick: Boolean = true,
    val tapToDrag: Boolean = true,
    val doubleTapWindowMs: Long = 160L,
    val tapTimeoutMs: Long = 220L,
    val multiTapTimeoutMs: Long = 300L,
    val longPressMs: Long = 500L,
    val longPressRightClick: Boolean = false,
    val doubleTapRadiusDp: Float = 64f,
    val swipeDistanceDp: Float = 56f,
    val pinchStepDp: Float = 32f,
    val pinchToZoom: Boolean = true,
    val axisLockRatio: Float = 1.8f,
    val scrollInertia: Boolean = true,
    val palmRejection: Boolean = true,
    val touchSlopPx: Float = 16f,
    val pxPerDp: Float = 2.625f
)

data class PointerSample(
    val id: Long,
    val xPx: Float,
    val yPx: Float,
    val prevXPx: Float,
    val prevYPx: Float,
    val pressed: Boolean,
    val prevPressed: Boolean,
    val isPalm: Boolean = false
)

interface GestureListener {
    fun onPointerDown()
    fun onMove(dxDp: Float, dyDp: Float, eventTimeMs: Long)
    fun onScroll(dxDp: Float, dyDp: Float)
    fun onTap(fingers: Int, count: Int)
    fun onLongPress() {}
    fun onTapDrag(active: Boolean)
    fun onPinchZoom(zoomIn: Boolean) {}
    fun onMultiSwipe(fingers: Int, direction: SwipeDirection)
    fun onVisualState(touching: Boolean, scrolling: Boolean, dragging: Boolean) {}
}
