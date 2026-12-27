package com.glidovo.remote.core.hid

import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.util.Log
import com.glidovo.remote.core.performance.PerformanceMetrics

/**
 * Owns every outgoing HID report on one dedicated high-priority thread (`hid-tx`).
 *
 * Key Glidovo improvements over upstream `hid-remote`:
 * - **Dual-lane priority queue**: [urgentOps] (mouse buttons, clicks, drag releases, live key
 *   transitions, consumer keys) always preempt bulk clipboard/snippet [bulkOps] — eliminating
 *   head-of-line blocking while guaranteeing any active bulk key finishes its key-up first.
 * - **Zero-allocation scratch buffers**: `mouseBuf`, `keyboardBuf`, and `consumerBuf` are reused
 *   on `hid-tx` to minimize GC pressure at 120–250 Hz.
 * - **Configurable motion pacing**: [motionIntervalMs] adapts to the active performance profile
 *   (4 ms Ultra / 8 ms Balanced & Precision / 16 ms Battery Saver).
 * - **No trailing retry sleep**: only sleeps between retry attempts, never after final failure.
 * - **Monotonic instrumentation**: records encode, submit, interval, queue depth, and drop counts
 *   into [metrics].
 */
class HidReportSender(
    private val transport: Transport,
    val metrics: PerformanceMetrics = PerformanceMetrics()
) {

    interface Transport {
        fun isReady(): Boolean
        fun send(reportId: Byte, data: ByteArray): Boolean
    }

    companion object {
        private const val TAG = "HidReportSender"
        const val DEFAULT_MOTION_INTERVAL_MS = 8L
        const val MIN_MOTION_INTERVAL_MS = 2L
        const val MAX_MOTION_INTERVAL_MS = 32L
        const val MAX_BULK_OPS = 4096

        private const val CLICK_HOLD_MS = 16L
        private const val MULTI_CLICK_GAP_MS = 50L
        private const val KEY_HOLD_MS = 14L
        private const val KEY_GAP_MS = 8L
        private const val CONSUMER_HOLD_MS = 40L
        private const val SYNC_DELAY_MS = 60L
        private const val SEND_RETRY_DELAY_MS = 3L
    }

    @Volatile var motionIntervalMs: Long = DEFAULT_MOTION_INTERVAL_MS
        set(value) {
            field = value.coerceIn(MIN_MOTION_INTERVAL_MS, MAX_MOTION_INTERVAL_MS)
        }

    private val thread = HandlerThread("hid-tx", Process.THREAD_PRIORITY_URGENT_DISPLAY).apply { start() }
    internal val txLooper = thread.looper
    private val handler = Handler(thread.looper)

    // ---- Motion accumulator (any thread, guarded by lock) ----
    private val lock = Any()
    private var pendingX = 0
    private var pendingY = 0
    private var pendingWheel = 0
    private var pendingPan = 0
    private var flushScheduled = false
    @Volatile private var lastMouseSendAt = 0L

    // ---- Reusable scratch buffers (hid-tx thread only) ----
    private val mouseBuf = ByteArray(HidConstants.MOUSE_REPORT_SIZE)
    private val keyboardBuf = ByteArray(HidConstants.KEYBOARD_REPORT_SIZE)
    private val consumerBuf = ByteArray(HidConstants.CONSUMER_REPORT_SIZE)

    // ---- Device state (hid-tx thread only) ----
    private var heldButtons = 0
    private var buttons = 0
    private var stickyModifiers = 0
    private val heldKeys = LinkedHashMap<Byte, Int>() // keyCode -> modifiers held with it

    private class Op(
        val gapAfterMs: Long,
        val isBulkKeyDown: Boolean = false,
        val isBulkKeyUp: Boolean = false,
        val action: () -> Unit
    )

    private val urgentOps = ArrayDeque<Op>()
    private val bulkOps = ArrayDeque<Op>()
    private var bulkKeyActive = false
    private var draining = false

    // Which report types changed since the last idle sync (hid-tx thread only).
    private var keyboardDirty = false
    private var buttonsDirty = false
    private var consumerDirty = false

    private val flushRunnable = Runnable { flushMotion() }
    private val drainRunnable = Runnable { drain() }
    private val syncRunnable = Runnable { syncState() }

    // ------------------------------------------------------------------
    // Pointer
    // ------------------------------------------------------------------

    fun move(dx: Int, dy: Int) = addMotion(dx, dy, 0, 0)

    fun scroll(wheel: Int, pan: Int) = addMotion(0, 0, wheel, pan)

    private fun addMotion(dx: Int, dy: Int, wheel: Int, pan: Int) {
        if (dx == 0 && dy == 0 && wheel == 0 && pan == 0) return
        if (!transport.isReady()) return
        synchronized(lock) {
            val coalesced = flushScheduled
            pendingX += dx
            pendingY += dy
            pendingWheel += wheel
            pendingPan += pan
            if (coalesced) {
                if (metrics.enabled) metrics.recordCoalescedMotion()
                return
            }
            flushScheduled = true
        }
        val wait = motionIntervalMs - (SystemClock.uptimeMillis() - lastMouseSendAt)
        if (wait > 0) handler.postDelayed(flushRunnable, wait) else handler.post(flushRunnable)
    }

    private fun flushMotion() {
        val x: Int
        val y: Int
        val w: Int
        val p: Int
        synchronized(lock) {
            x = pendingX; y = pendingY; w = pendingWheel; p = pendingPan
            pendingX = 0; pendingY = 0; pendingWheel = 0; pendingPan = 0
            flushScheduled = false
        }
        HidReports.forEachMotionChunk(x, y, w, p) { cx, cy, cw, cp ->
            sendMouse(cx, cy, cw, cp)
        }
    }

    private fun sendMouse(dx: Int = 0, dy: Int = 0, wheel: Int = 0, pan: Int = 0) {
        if (dx == 0 && dy == 0 && wheel == 0 && pan == 0) buttonsDirty = true
        if (metrics.enabled) {
            val t0 = System.nanoTime()
            HidReports.encodeMouseInto(mouseBuf, buttons, dx, dy, wheel, pan)
            metrics.recordReportGeneration(System.nanoTime() - t0)
        } else {
            HidReports.encodeMouseInto(mouseBuf, buttons, dx, dy, wheel, pan)
        }
        send(HidConstants.REPORT_ID_MOUSE, mouseBuf, isMouseReport = true)
        lastMouseSendAt = SystemClock.uptimeMillis()
    }

    /** Buttons that stay down until changed again (physical buttons, drag lock, tap-drag). */
    fun setHeldButtons(mask: Int) = enqueueUrgent(Op(0) {
        heldButtons = mask
        if (buttons != mask) {
            buttons = mask
            sendMouse()
        }
    })

    fun click(mask: Int, count: Int = 1) {
        val sequence = ArrayList<Op>(count * 2)
        repeat(count) { i ->
            sequence += Op(CLICK_HOLD_MS) {
                buttons = heldButtons or mask
                sendMouse()
            }
            sequence += Op(if (i < count - 1) MULTI_CLICK_GAP_MS else 0) {
                buttons = heldButtons
                sendMouse()
            }
        }
        enqueueUrgent(*sequence.toTypedArray())
    }

    // ------------------------------------------------------------------
    // Keyboard
    // ------------------------------------------------------------------

    fun setStickyModifiers(mask: Int) = enqueueUrgent(Op(0) {
        if (stickyModifiers != mask) {
            stickyModifiers = mask
            sendKeyboard()
        }
    })

    fun keyDown(modifiers: Int, keyCode: Byte) = enqueueUrgent(Op(0) {
        heldKeys.remove(keyCode)
        heldKeys[keyCode] = modifiers
        sendKeyboard()
    })

    fun keyUp(keyCode: Byte) = enqueueUrgent(Op(0) {
        if (heldKeys.remove(keyCode) != null) sendKeyboard()
    })

    fun tapKey(modifiers: Int, keyCode: Byte) = enqueueUrgent(*tapOps(modifiers, keyCode, bulk = false))

    /**
     * Queues a bulk sequence (clipboard / snippet typing) in the lower-priority lane so mouse
     * clicks and button transitions can preempt cleanly between completed keystrokes.
     */
    fun typeKeys(events: List<CharToHidMapper.HidKeyEvent>, onDone: (() -> Unit)? = null) {
        val cappedEvents = if (events.size * 2 > MAX_BULK_OPS) events.take(MAX_BULK_OPS / 2) else events
        val sequence = ArrayList<Op>(cappedEvents.size * 2 + 1)
        for (event in cappedEvents) {
            val pair = tapOps(event.modifier.toInt(), event.keyCode, bulk = true)
            sequence += pair[0]
            sequence += pair[1]
        }
        if (onDone != null) {
            sequence += Op(0) { onDone() }
        }
        handler.post {
            val room = (MAX_BULK_OPS - bulkOps.size).coerceAtLeast(0)
            if (room > 0) {
                val count = minOf(sequence.size, room)
                for (i in 0 until count) bulkOps.addLast(sequence[i])
            }
            if (metrics.enabled) metrics.updateQueueDepth(urgentOps.size + bulkOps.size)
            if (!draining) drain()
        }
    }

    /** Cancels pending bulk typing while releasing any active pressed keys safely. */
    fun cancelTyping() {
        handler.post {
            bulkOps.clear()
            bulkKeyActive = false
            heldKeys.clear()
            if (transport.isReady()) sendKeyboard()
            if (metrics.enabled) metrics.updateQueueDepth(urgentOps.size + bulkOps.size)
        }
    }

    private fun tapOps(modifiers: Int, keyCode: Byte, bulk: Boolean): Array<Op> {
        val mods = modifiers and 0xFF
        val down = Op(KEY_HOLD_MS, isBulkKeyDown = bulk) {
            if (mods != 0 && (currentModifiers() and mods) != mods) {
                keyboardDirty = true
                if (metrics.enabled) {
                    val t0 = System.nanoTime()
                    HidReports.encodeKeyboardInto(keyboardBuf, currentModifiers() or mods, heldKeys.keys)
                    metrics.recordReportGeneration(System.nanoTime() - t0)
                } else {
                    HidReports.encodeKeyboardInto(keyboardBuf, currentModifiers() or mods, heldKeys.keys)
                }
                send(HidConstants.REPORT_ID_KEYBOARD, keyboardBuf, isMouseReport = false)
            }
            heldKeys.remove(keyCode)
            heldKeys[keyCode] = mods
            sendKeyboard()
        }
        val up = Op(KEY_GAP_MS, isBulkKeyUp = bulk) {
            heldKeys.remove(keyCode)
            sendKeyboard()
        }
        return arrayOf(down, up)
    }

    private fun currentModifiers(): Int {
        var mods = stickyModifiers
        for (m in heldKeys.values) mods = mods or m
        return mods and 0xFF
    }

    private fun sendKeyboard() {
        keyboardDirty = true
        if (metrics.enabled) {
            val t0 = System.nanoTime()
            HidReports.encodeKeyboardInto(keyboardBuf, currentModifiers(), heldKeys.keys)
            metrics.recordReportGeneration(System.nanoTime() - t0)
        } else {
            HidReports.encodeKeyboardInto(keyboardBuf, currentModifiers(), heldKeys.keys)
        }
        send(HidConstants.REPORT_ID_KEYBOARD, keyboardBuf, isMouseReport = false)
    }

    // ------------------------------------------------------------------
    // Consumer (media) keys
    // ------------------------------------------------------------------

    fun tapConsumer(usage: Int) = enqueueUrgent(
        Op(CONSUMER_HOLD_MS) {
            consumerDirty = true
            sendConsumer(usage)
        },
        Op(0) { sendConsumer(HidConsumerKeys.NONE) }
    )

    private fun sendConsumer(usage: Int) {
        if (metrics.enabled) {
            val t0 = System.nanoTime()
            HidReports.encodeConsumerInto(consumerBuf, usage)
            metrics.recordReportGeneration(System.nanoTime() - t0)
        } else {
            HidReports.encodeConsumerInto(consumerBuf, usage)
        }
        send(HidConstants.REPORT_ID_CONSUMER, consumerBuf, isMouseReport = false)
    }

    // ------------------------------------------------------------------
    // Lifecycle
    // ------------------------------------------------------------------

    fun releaseAll() {
        synchronized(lock) {
            pendingX = 0; pendingY = 0; pendingWheel = 0; pendingPan = 0
        }
        handler.post {
            urgentOps.clear()
            bulkOps.clear()
            bulkKeyActive = false
            handler.removeCallbacks(drainRunnable)
            handler.removeCallbacks(syncRunnable)
            keyboardDirty = false
            buttonsDirty = false
            consumerDirty = false
            draining = false
            heldButtons = 0
            buttons = 0
            stickyModifiers = 0
            heldKeys.clear()
            if (metrics.enabled) metrics.updateQueueDepth(0)
            if (transport.isReady()) {
                HidReports.encodeMouseInto(mouseBuf, 0, 0, 0, 0, 0)
                HidReports.encodeKeyboardInto(keyboardBuf, 0, emptyList())
                HidReports.encodeConsumerInto(consumerBuf, HidConsumerKeys.NONE)
                send(HidConstants.REPORT_ID_MOUSE, mouseBuf, isMouseReport = true)
                send(HidConstants.REPORT_ID_KEYBOARD, keyboardBuf, isMouseReport = false)
                send(HidConstants.REPORT_ID_CONSUMER, consumerBuf, isMouseReport = false)
            }
        }
    }

    fun shutdown() {
        handler.removeCallbacksAndMessages(null)
        thread.quitSafely()
    }

    // ------------------------------------------------------------------

    private fun enqueueUrgent(vararg newOps: Op) {
        handler.post {
            for (op in newOps) urgentOps.addLast(op)
            if (metrics.enabled) metrics.updateQueueDepth(urgentOps.size + bulkOps.size)
            if (!draining) drain()
        }
    }

    private fun nextOp(): Op? {
        // Never leave a bulk key stuck down when preempting to urgent mouse/key ops.
        if (bulkKeyActive && bulkOps.isNotEmpty() && bulkOps.first().isBulkKeyUp) {
            return bulkOps.removeFirst()
        }
        if (urgentOps.isNotEmpty()) return urgentOps.removeFirst()
        if (bulkOps.isNotEmpty()) return bulkOps.removeFirst()
        return null
    }

    private fun drain() {
        draining = true
        while (true) {
            val op = nextOp() ?: break
            if (op.isBulkKeyDown) bulkKeyActive = true
            if (op.isBulkKeyUp) bulkKeyActive = false
            if (metrics.enabled) metrics.updateQueueDepth(urgentOps.size + bulkOps.size)

            flushMotion()
            op.action()

            if (op.gapAfterMs > 0 && (urgentOps.isNotEmpty() || bulkOps.isNotEmpty())) {
                handler.postDelayed(drainRunnable, op.gapAfterMs)
                return
            }
        }
        draining = false
        if (metrics.enabled) metrics.updateQueueDepth(0)
        if (keyboardDirty || buttonsDirty || consumerDirty) {
            handler.removeCallbacks(syncRunnable)
            handler.postDelayed(syncRunnable, SYNC_DELAY_MS)
        }
    }

    /** Re-sends the settled state once idle so a dropped key-up never sticks on the host. */
    private fun syncState() {
        if (draining || urgentOps.isNotEmpty() || bulkOps.isNotEmpty()) return
        if (keyboardDirty) sendKeyboard()
        if (buttonsDirty) {
            HidReports.encodeMouseInto(mouseBuf, buttons, 0, 0, 0, 0)
            send(HidConstants.REPORT_ID_MOUSE, mouseBuf, isMouseReport = true)
        }
        if (consumerDirty) sendConsumer(HidConsumerKeys.NONE)
        keyboardDirty = false
        buttonsDirty = false
        consumerDirty = false
    }

    private fun send(reportId: Byte, data: ByteArray, isMouseReport: Boolean) {
        val maxAttempts = 2
        val record = metrics.enabled
        for (attempt in 0 until maxAttempts) {
            if (!transport.isReady()) return
            val t0 = if (record) System.nanoTime() else 0L
            val ok = try {
                transport.send(reportId, data)
            } catch (e: Exception) {
                Log.w(TAG, "sendReport($reportId) failed", e)
                false
            }
            if (ok) {
                if (record) {
                    val t1 = System.nanoTime()
                    metrics.recordReportSubmission(t1 - t0, isMouseReport, succeeded = true, nowNs = t1)
                }
                return
            }
            if (attempt < maxAttempts - 1) {
                if (record) metrics.recordRetry()
                Log.v(TAG, "sendReport($reportId) rejected (attempt ${attempt + 1}), retrying")
                SystemClock.sleep(SEND_RETRY_DELAY_MS)
            } else {
                if (record) {
                    val t1 = System.nanoTime()
                    metrics.recordReportSubmission(t1 - t0, isMouseReport, succeeded = false, nowNs = t1)
                }
                Log.v(TAG, "sendReport($reportId) failed after $maxAttempts attempts")
            }
        }
    }
}
