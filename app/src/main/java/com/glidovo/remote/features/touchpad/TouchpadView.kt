package com.glidovo.remote.features.touchpad

import android.annotation.SuppressLint
import android.os.Build
import android.view.InputDevice
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glidovo.remote.core.gesture.ScrollAxis
import com.glidovo.remote.core.gesture.SwipeDirection
import com.glidovo.remote.ui.theme.AppTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot

private const val TAP_TIMEOUT_MS = 220L
private const val MULTI_TAP_TIMEOUT_MS = 300L
private const val DOUBLE_TAP_RADIUS_DP = 64f
private const val SWIPE_DISTANCE_DP = 56f
private const val PINCH_STEP_DP = 32f
private const val AXIS_LOCK_RATIO = 1.8f
private const val FLING_MIN_DP_PER_MS = 0.35f
private const val FLING_STOP_DP_PER_MS = 0.02f
private const val FLING_DECAY_TAU_MS = 325f

private fun lockAxis(v: Offset, axis: ScrollAxis): Offset = when (axis) {
    ScrollAxis.VERTICAL -> Offset(0f, v.y)
    ScrollAxis.HORIZONTAL -> Offset(v.x, 0f)
    else -> v
}

@SuppressLint("WrongConstant")
@Composable
fun TouchpadView(
    isConnected: Boolean,
    isDragLockActive: Boolean,
    isTapDragActive: Boolean,
    tapToClick: Boolean,
    tapToDrag: Boolean,
    scrollInertia: Boolean,
    onPointerDown: () -> Unit,
    onPointerMove: (dxDp: Float, dyDp: Float, eventTimeMs: Long) -> Unit,
    onScroll: (dxDp: Float, dyDp: Float) -> Unit,
    onTap: (fingers: Int, count: Int) -> Unit,
    onTapDrag: (active: Boolean) -> Unit,
    onSwipe: (SwipeDirection) -> Unit,
    modifier: Modifier = Modifier,
    onMultiSwipe: (fingers: Int, direction: SwipeDirection) -> Unit = { _, dir -> onSwipe(dir) },
    onLongPress: () -> Unit = {},
    onPinchZoom: (zoomIn: Boolean) -> Unit = {},
    onGestureTimingNs: (Long) -> Unit = {},
    doubleTapWindowMs: Long = 160L,
    longPressMs: Long = 500L,
    longPressRightClick: Boolean = false,
    pinchToZoom: Boolean = true,
    palmRejection: Boolean = true,
    showDotGrid: Boolean = true,
    reducedEffects: Boolean = false
) {
    // Gesture code runs in a long-lived pointerInput coroutine, so it must read the latest values.
    val curTapToClick by rememberUpdatedState(tapToClick)
    val curTapToDrag by rememberUpdatedState(tapToDrag)
    val curInertia by rememberUpdatedState(scrollInertia)
    val curDoubleTapMs by rememberUpdatedState(doubleTapWindowMs)
    val curLongPressMs by rememberUpdatedState(longPressMs)
    val curLongPressRight by rememberUpdatedState(longPressRightClick)
    val curPinchZoom by rememberUpdatedState(pinchToZoom)
    val curReducedEffects by rememberUpdatedState(reducedEffects)
    val pointerDown by rememberUpdatedState(onPointerDown)
    val pointerMove by rememberUpdatedState(onPointerMove)
    val scroll by rememberUpdatedState(onScroll)
    val tap by rememberUpdatedState(onTap)
    val tapDrag by rememberUpdatedState(onTapDrag)
    val multiSwipe by rememberUpdatedState(onMultiSwipe)
    val longPress by rememberUpdatedState(onLongPress)
    val pinchZoom by rememberUpdatedState(onPinchZoom)

    val scope = rememberCoroutineScope()
    // Read only in the draw phase, so per-event updates redraw without recomposing.
    val touchPoints = remember { mutableStateOf(emptyList<Offset>()) }
    val lastPoints = remember { arrayOf(emptyList<Offset>()) }
    var isTouching by remember { mutableStateOf(false) }
    var isScrolling by remember { mutableStateOf(false) }
    var hasTouched by remember { mutableStateOf(false) }

    // Deliver touch events as soon as the digitizer produces them instead of batching them to
    // the next display frame (restored from proven 041413f baseline: removes 8-16 ms batching lag).
    val view = LocalView.current
    DisposableEffect(view) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.requestUnbufferedDispatch(InputDevice.SOURCE_TOUCHSCREEN)
        }
        onDispose {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                view.requestUnbufferedDispatch(0)
            }
        }
    }

    val colors = AppTheme.colors
    val accent = colors.accent
    val dragging = isDragLockActive || isTapDragActive
    val borderColor by animateColorAsState(
        targetValue = if (dragging) colors.warning.copy(alpha = 0.85f) else colors.outline,
        animationSpec = tween(if (reducedEffects) 0 else 180),
        label = "pad_border"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (isTouching && !reducedEffects) 1f else 0f,
        animationSpec = tween(if (reducedEffects) 0 else if (isTouching) 50 else 240),
        label = "touch_glow"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(28.dp))
            .background(
                if (reducedEffects) Brush.verticalGradient(listOf(colors.surface, colors.surface))
                else Brush.verticalGradient(listOf(colors.surface, colors.background))
            )
            .border(1.dp, borderColor, RoundedCornerShape(28.dp))
            .testTag("touchpad_surface")
            .semantics { contentDescription = "Touchpad" }
            .drawWithCache {
                if (!showDotGrid) {
                    onDrawBehind { }
                } else {
                    val spacing = 26.dp.toPx()
                    val points = ArrayList<Offset>()
                    var x = spacing
                    while (x < size.width - spacing / 2) {
                        var y = spacing
                        while (y < size.height - spacing / 2) {
                            points += Offset(x, y)
                            y += spacing
                        }
                        x += spacing
                    }
                    val dotColor = colors.outlineStrong.copy(alpha = 0.45f)
                    val dotSize = 2.dp.toPx()
                    onDrawBehind {
                        drawPoints(points, PointMode.Points, dotColor, strokeWidth = dotSize, cap = StrokeCap.Round)
                    }
                }
            }
            .drawBehind {
                if (glowAlpha > 0f && !reducedEffects) {
                    val halo = 42.dp.toPx()
                    val live = touchPoints.value
                    val pts = live.ifEmpty { lastPoints[0] }
                    for (i in 0 until pts.size) {
                        val point = pts[i]
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(accent.copy(alpha = 0.24f * glowAlpha), Color.Transparent),
                                center = point,
                                radius = halo
                            ),
                            radius = halo,
                            center = point
                        )
                        drawCircle(accent.copy(alpha = 0.85f * glowAlpha), radius = 6.dp.toPx(), center = point)
                    }
                }
            }
            .pointerInput(Unit) {
                val slop = viewConfiguration.touchSlop
                val pxPerDp = density
                var lastTapUpTime = 0L
                var lastTapPos = Offset.Zero
                var pendingTap: Job? = null
                var inertia: Job? = null
                var longPressJob: Job? = null
                val velocity = VelocityTracker()
                val drawPts = ArrayList<Offset>(4)

                fun startInertia(vxDpMs: Float, vyDpMs: Float) {
                    inertia = scope.launch {
                        var vx = vxDpMs
                        var vy = vyDpMs
                        var last = withFrameNanos { it }
                        while (isActive) {
                            val now = withFrameNanos { it }
                            val dt = (now - last) / 1_000_000f
                            last = now
                            val decay = exp(-dt / FLING_DECAY_TAU_MS)
                            vx *= decay
                            vy *= decay
                            if (hypot(vx, vy) < FLING_STOP_DP_PER_MS) break
                            scroll(vx * dt, vy * dt)
                        }
                    }
                }

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    inertia?.cancel()
                    longPressJob?.cancel()
                    hasTouched = true
                    isTouching = true
                    pointerDown()

                    val start = down.uptimeMillis
                    val doubleTapWindow = curDoubleTapMs
                    val tapDragEnabled = curTapToClick && curTapToDrag && doubleTapWindow > 0L
                    var candidate = tapDragEnabled &&
                        pendingTap?.isActive == true &&
                        start - lastTapUpTime < doubleTapWindow &&
                        (down.position - lastTapPos).getDistance() < DOUBLE_TAP_RADIUS_DP * pxPerDp
                    if (pendingTap?.isActive == true) {
                        pendingTap?.cancel()
                        if (!candidate) tap(1, 1)
                    }
                    pendingTap = null

                    var maxPointers = 1
                    var travel = 0f
                    var dragging = false
                    var longPressFired = false
                    var multiTravel = 0f
                    var axis = ScrollAxis.UNDECIDED
                    var axisProbe = Offset.Zero
                    var swipeAccum = Offset.Zero
                    var swiped = false
                    var pinchAccumDp = 0f
                    var prevPinchDistPx = -1f
                    var scrollPos = Offset.Zero
                    velocity.resetTracking()
                    var endTime = start
                    var endPos = down.position

                    if (curLongPressRight && !candidate) {
                        val lpDelay = curLongPressMs
                        longPressJob = scope.launch {
                            delay(lpDelay)
                            if (isActive && maxPointers == 1 && !dragging && travel <= slop) {
                                longPressFired = true
                                longPress()
                            }
                        }
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val changes = event.changes
                        val n = changes.size
                        var pressedCount = 0
                        var firstIdx = -1
                        var secondIdx = -1

                        for (i in 0 until n) {
                            val c = changes[i]
                            if (c.uptimeMillis > endTime) endTime = c.uptimeMillis
                            if (c.pressed) {
                                if (firstIdx < 0) firstIdx = i else if (secondIdx < 0) secondIdx = i
                                pressedCount++
                            }
                        }

                        if (pressedCount > 0 && !curReducedEffects) {
                            drawPts.clear()
                            for (i in 0 until n) {
                                val c = changes[i]
                                if (c.pressed) drawPts.add(c.position)
                            }
                            val snapshot = ArrayList(drawPts)
                            touchPoints.value = snapshot
                            lastPoints[0] = snapshot
                        }

                        if (pressedCount == 0) {
                            if (n > 0) endPos = changes[0].position
                            for (i in 0 until n) changes[i].consume()
                            break
                        }

                        if (pressedCount > maxPointers) {
                            maxPointers = pressedCount
                            longPressJob?.cancel()
                            if (candidate && !dragging) {
                                tap(1, 1)
                                candidate = false
                            }
                            prevPinchDistPx = -1f
                            pinchAccumDp = 0f
                        }

                        when {
                            maxPointers == 1 -> {
                                val c = changes[firstIdx]
                                if (c.previousPressed) {
                                    val dx = c.position.x - c.previousPosition.x
                                    val dy = c.position.y - c.previousPosition.y
                                    if (dx != 0f || dy != 0f) {
                                        travel += hypot(dx, dy)
                                        if (travel > slop) longPressJob?.cancel()
                                        if (candidate && !dragging && travel > slop) {
                                            dragging = true
                                            tapDrag(true)
                                        }
                                        if (!longPressFired) {
                                            pointerMove(dx / pxPerDp, dy / pxPerDp, c.uptimeMillis)
                                        }
                                    }
                                }
                            }

                            maxPointers == 2 -> {
                                if (pressedCount >= 2 && secondIdx >= 0) {
                                    val a = changes[firstIdx]
                                    val b = changes[secondIdx]
                                    if (a.previousPressed && b.previousPressed) {
                                        val dx = ((a.position.x - a.previousPosition.x) + (b.position.x - b.previousPosition.x)) * 0.5f
                                        val dy = ((a.position.y - a.previousPosition.y) + (b.position.y - b.previousPosition.y)) * 0.5f
                                        val d = Offset(dx, dy)
                                        multiTravel += hypot(dx, dy)

                                        val curDist = hypot(b.position.x - a.position.x, b.position.y - a.position.y)
                                        if (curPinchZoom && prevPinchDistPx >= 0f && !isScrolling) {
                                            pinchAccumDp += (curDist - prevPinchDistPx) / pxPerDp
                                            if (abs(pinchAccumDp) >= PINCH_STEP_DP) {
                                                val zoomIn = pinchAccumDp > 0f
                                                pinchZoom(zoomIn)
                                                pinchAccumDp -= if (zoomIn) PINCH_STEP_DP else -PINCH_STEP_DP
                                                axisProbe = Offset.Zero
                                                multiTravel = 0f
                                            }
                                        }
                                        prevPinchDistPx = curDist

                                        scrollPos += d
                                        velocity.addPosition(a.uptimeMillis, scrollPos)

                                        if (axis == ScrollAxis.UNDECIDED) {
                                            axisProbe += d
                                            if (multiTravel > slop) {
                                                axis = when {
                                                    abs(axisProbe.y) > abs(axisProbe.x) * AXIS_LOCK_RATIO -> ScrollAxis.VERTICAL
                                                    abs(axisProbe.x) > abs(axisProbe.y) * AXIS_LOCK_RATIO -> ScrollAxis.HORIZONTAL
                                                    else -> ScrollAxis.FREE
                                                }
                                                isScrolling = true
                                                val p = lockAxis(axisProbe, axis)
                                                scroll(p.x / pxPerDp, p.y / pxPerDp)
                                            }
                                        } else {
                                            val p = lockAxis(d, axis)
                                            if (p.x != 0f || p.y != 0f) {
                                                scroll(p.x / pxPerDp, p.y / pxPerDp)
                                            }
                                        }
                                    }
                                }
                            }

                            else -> {
                                var sx = 0f
                                var sy = 0f
                                var movingCount = 0
                                for (i in 0 until n) {
                                    val c = changes[i]
                                    if (c.pressed && c.previousPressed) {
                                        sx += c.position.x - c.previousPosition.x
                                        sy += c.position.y - c.previousPosition.y
                                        movingCount++
                                    }
                                }
                                if (movingCount > 0 && !swiped) {
                                    val dx = sx / movingCount
                                    val dy = sy / movingCount
                                    multiTravel += hypot(dx, dy)
                                    swipeAccum += Offset(dx, dy)
                                    if (swipeAccum.getDistance() > SWIPE_DISTANCE_DP * pxPerDp) {
                                        swiped = true
                                        val dir = if (abs(swipeAccum.x) > abs(swipeAccum.y)) {
                                            if (swipeAccum.x > 0f) SwipeDirection.RIGHT else SwipeDirection.LEFT
                                        } else {
                                            if (swipeAccum.y > 0f) SwipeDirection.DOWN else SwipeDirection.UP
                                        }
                                        multiSwipe(maxPointers.coerceAtMost(4), dir)
                                    }
                                }
                            }
                        }

                        for (i in 0 until n) changes[i].consume()
                    }

                    longPressJob?.cancel()
                    isTouching = false
                    touchPoints.value = emptyList()
                    val duration = endTime - start
                    when {
                        dragging -> tapDrag(false)
                        longPressFired -> Unit

                        maxPointers == 1 -> {
                            val isTap = travel <= slop && duration < TAP_TIMEOUT_MS
                            if (candidate) {
                                tap(1, if (isTap) 2 else 1)
                            } else if (isTap && curTapToClick) {
                                if (tapDragEnabled) {
                                    lastTapUpTime = endTime
                                    lastTapPos = endPos
                                    pendingTap = scope.launch {
                                        delay(doubleTapWindow)
                                        tap(1, 1)
                                    }
                                } else {
                                    tap(1, 1)
                                }
                            }
                        }

                        maxPointers == 2 -> {
                            if (axis == ScrollAxis.UNDECIDED) {
                                if (curTapToClick && multiTravel <= slop * 1.5f && duration < MULTI_TAP_TIMEOUT_MS) {
                                    tap(2, 1)
                                }
                            } else if (curInertia) {
                                val v = velocity.calculateVelocity()
                                val locked = lockAxis(Offset(v.x, v.y), axis)
                                val vx = locked.x / pxPerDp / 1000f
                                val vy = locked.y / pxPerDp / 1000f
                                if (hypot(vx, vy) > FLING_MIN_DP_PER_MS) startInertia(vx, vy)
                            }
                            isScrolling = false
                        }

                        else -> {
                            if (!swiped && curTapToClick && multiTravel <= slop * 2f && duration < MULTI_TAP_TIMEOUT_MS) {
                                tap(maxPointers.coerceAtMost(4), 1)
                            }
                        }
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusPill(
                visible = isDragLockActive,
                icon = Icons.Rounded.Lock,
                text = "DRAG LOCK",
                color = colors.warning
            )
            StatusPill(
                visible = isTapDragActive && !isDragLockActive,
                icon = Icons.Rounded.PanTool,
                text = "DRAGGING",
                color = colors.warning
            )
            StatusPill(
                visible = isScrolling,
                icon = Icons.Rounded.UnfoldMore,
                text = "SCROLLING",
                color = accent
            )
        }

        AnimatedVisibility(
            visible = !isConnected,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(34.dp))
                Spacer(Modifier.size(8.dp))
                Text("Not connected", color = colors.textSecondary, style = MaterialTheme.typography.titleSmall)
                Text(
                    "Tap the status bar above to connect a Windows PC",
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            }
        }

        AnimatedVisibility(
            visible = !hasTouched,
            enter = fadeIn(),
            exit = fadeOut(tween(500)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = buildString {
                    append("1 finger move")
                    if (tapToClick) append(" · Tap click · 2-finger right-click")
                    append("\n2 fingers scroll / pinch · 3-finger swipe views")
                },
                color = colors.textMuted,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun StatusPill(visible: Boolean, icon: ImageVector, text: String, color: Color) {
    AnimatedVisibility(visible = visible, enter = fadeIn(tween(120)), exit = fadeOut(tween(200))) {
        Surface(
            color = color.copy(alpha = 0.14f),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, color.copy(alpha = 0.6f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            }
        }
    }
}
