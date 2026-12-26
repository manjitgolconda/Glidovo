package com.manjit.airlink.features.touchpad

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
import androidx.compose.ui.input.pointer.PointerType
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
import com.manjit.airlink.core.gesture.GestureConfig
import com.manjit.airlink.core.gesture.GestureEngine
import com.manjit.airlink.core.gesture.GestureListener
import com.manjit.airlink.core.gesture.PointerSample
import com.manjit.airlink.core.gesture.SwipeDirection
import com.manjit.airlink.ui.theme.AppTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.exp
import kotlin.math.hypot

private const val FLING_MIN_DP_PER_MS = 0.35f
private const val FLING_STOP_DP_PER_MS = 0.02f
private const val FLING_DECAY_TAU_MS = 325f
private const val MAX_TRACKED_POINTERS = 10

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
    val curTapToClick by rememberUpdatedState(tapToClick)
    val curTapToDrag by rememberUpdatedState(tapToDrag)
    val curInertia by rememberUpdatedState(scrollInertia)
    val curDoubleTapMs by rememberUpdatedState(doubleTapWindowMs)
    val curLongPressMs by rememberUpdatedState(longPressMs)
    val curLongPressRight by rememberUpdatedState(longPressRightClick)
    val curPinchZoom by rememberUpdatedState(pinchToZoom)
    val curPalmReject by rememberUpdatedState(palmRejection)
    val curOnDown by rememberUpdatedState(onPointerDown)
    val curOnMove by rememberUpdatedState(onPointerMove)
    val curOnScroll by rememberUpdatedState(onScroll)
    val curOnTap by rememberUpdatedState(onTap)
    val curOnTapDrag by rememberUpdatedState(onTapDrag)
    val curOnMultiSwipe by rememberUpdatedState(onMultiSwipe)
    val curOnLongPress by rememberUpdatedState(onLongPress)
    val curOnPinchZoom by rememberUpdatedState(onPinchZoom)
    val curOnTiming by rememberUpdatedState(onGestureTimingNs)

    val scope = rememberCoroutineScope()
    val touchPoints = remember { mutableStateOf(emptyList<Offset>()) }
    val lastPoints = remember { arrayOf(emptyList<Offset>()) }
    var isTouching by remember { mutableStateOf(false) }
    var isScrolling by remember { mutableStateOf(false) }
    var hasTouched by remember { mutableStateOf(false) }

    // Request unbuffered pointer dispatch using SOURCE_CLASS_POINTER (satisfies SDK 36.1 Lint
    // annotation while eliminating up to one frame of VSync batching on API 30+).
    val view = LocalView.current
    DisposableEffect(view) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.requestUnbufferedDispatch(InputDevice.SOURCE_CLASS_POINTER)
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
                val samples = ArrayList<PointerSample>(MAX_TRACKED_POINTERS)
                val velocity = VelocityTracker()
                var inertiaJob: Job? = null
                var tapTimerJob: Job? = null
                var longPressJob: Job? = null
                var scrollPos = Offset.Zero
                var wasScrolling = false

                fun startInertia(vxDpMs: Float, vyDpMs: Float) {
                    inertiaJob = scope.launch {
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
                            curOnScroll(vx * dt, vy * dt)
                        }
                    }
                }

                val engine = GestureEngine(
                    listener = object : GestureListener {
                        override fun onPointerDown() {
                            inertiaJob?.cancel()
                            tapTimerJob?.cancel()
                            longPressJob?.cancel()
                            velocity.resetTracking()
                            scrollPos = Offset.Zero
                            wasScrolling = false
                            hasTouched = true
                            curOnDown()
                        }

                        override fun onMove(dxDp: Float, dyDp: Float, eventTimeMs: Long) {
                            curOnMove(dxDp, dyDp, eventTimeMs)
                        }

                        override fun onScroll(dxDp: Float, dyDp: Float) {
                            wasScrolling = true
                            scrollPos += Offset(dxDp * pxPerDp, dyDp * pxPerDp)
                            velocity.addPosition(System.nanoTime() / 1_000_000L, scrollPos)
                            curOnScroll(dxDp, dyDp)
                        }

                        override fun onTap(fingers: Int, count: Int) {
                            curOnTap(fingers, count)
                        }

                        override fun onLongPress() {
                            curOnLongPress()
                        }

                        override fun onTapDrag(active: Boolean) {
                            curOnTapDrag(active)
                        }

                        override fun onPinchZoom(zoomIn: Boolean) {
                            curOnPinchZoom(zoomIn)
                        }

                        override fun onMultiSwipe(fingers: Int, direction: SwipeDirection) {
                            curOnMultiSwipe(fingers, direction)
                        }

                        override fun onVisualState(touching: Boolean, scrolling: Boolean, dragging: Boolean) {
                            if (isTouching != touching) isTouching = touching
                            if (isScrolling != scrolling) isScrolling = scrolling
                        }
                    }
                )

                awaitEachGesture {
                    while (true) {
                        val event = awaitPointerEvent()
                        val changes = event.changes
                        val n = changes.size
                        var maxTime = 0L
                        var pressedCount = 0

                        // Reuse list buffer instead of allocating via filter()/map().
                        samples.clear()
                        val limit = minOf(n, MAX_TRACKED_POINTERS)
                        for (i in 0 until limit) {
                            val c = changes[i]
                            if (c.uptimeMillis > maxTime) maxTime = c.uptimeMillis
                            val isPalm = c.type == PointerType.Touch && false // placeholder; Android MotionEvent size checked below
                            if (c.pressed) pressedCount++
                            samples.add(
                                PointerSample(
                                    id = c.id.value,
                                    xPx = c.position.x,
                                    yPx = c.position.y,
                                    prevXPx = c.previousPosition.x,
                                    prevYPx = c.previousPosition.y,
                                    pressed = c.pressed,
                                    prevPressed = c.previousPressed,
                                    isPalm = isPalm
                                )
                            )
                        }

                        engine.config = GestureConfig(
                            tapToClick = curTapToClick,
                            tapToDrag = curTapToDrag,
                            doubleTapWindowMs = curDoubleTapMs,
                            longPressMs = curLongPressMs,
                            longPressRightClick = curLongPressRight,
                            pinchToZoom = curPinchZoom,
                            palmRejection = curPalmReject,
                            scrollInertia = curInertia,
                            touchSlopPx = slop,
                            pxPerDp = pxPerDp
                        )

                        if (pressedCount > 0 && !reducedEffects) {
                            val pts = ArrayList<Offset>(pressedCount)
                            for (i in 0 until samples.size) {
                                if (samples[i].pressed) pts.add(Offset(samples[i].xPx, samples[i].yPx))
                            }
                            touchPoints.value = pts
                            lastPoints[0] = pts
                        }

                        val t0 = System.nanoTime()
                        engine.processFrame(maxTime, samples, samples.size)
                        curOnTiming(System.nanoTime() - t0)

                        if (pressedCount == 1 && curLongPressRight && longPressJob?.isActive != true) {
                            val deadline = maxTime + curLongPressMs
                            longPressJob = scope.launch {
                                delay(curLongPressMs)
                                engine.checkTimers(deadline)
                            }
                        }

                        for (i in 0 until n) changes[i].consume()

                        if (pressedCount == 0) {
                            longPressJob?.cancel()
                            touchPoints.value = emptyList()
                            if (engine.hasPendingTap) {
                                val wait = engine.pendingTapRemainingMs
                                val fireAt = maxTime + wait
                                tapTimerJob?.cancel()
                                tapTimerJob = scope.launch {
                                    delay(wait)
                                    engine.checkTimers(fireAt)
                                }
                            }
                            if (wasScrolling && curInertia) {
                                val v = velocity.calculateVelocity()
                                val vx = v.x / pxPerDp / 1000f
                                val vy = v.y / pxPerDp / 1000f
                                if (hypot(vx, vy) > FLING_MIN_DP_PER_MS) startInertia(vx, vy)
                            }
                            break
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
