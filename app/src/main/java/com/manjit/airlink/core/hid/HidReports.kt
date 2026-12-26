package com.manjit.airlink.core.hid

import kotlin.math.abs
import kotlin.math.max

/**
 * Pure encoders for the report layouts declared in [HidConstants.HID_REPORT_DESCRIPTOR].
 * Provides both allocating convenience builders (for tests/control paths) and zero-allocation
 * `encode*Into` / [forEachMotionChunk] hot-path helpers for `HidReportSender`.
 */
object HidReports {

    @PublishedApi
    internal const val AXIS_LIMIT = 127

    data class MouseChunk(val dx: Int, val dy: Int, val wheel: Int, val pan: Int)

    fun mouse(buttons: Int, dx: Int, dy: Int, wheel: Int = 0, pan: Int = 0): ByteArray {
        val out = ByteArray(HidConstants.MOUSE_REPORT_SIZE)
        encodeMouseInto(out, buttons, dx, dy, wheel, pan)
        return out
    }

    fun encodeMouseInto(out: ByteArray, buttons: Int, dx: Int, dy: Int, wheel: Int = 0, pan: Int = 0) {
        out[0] = (buttons and 0x1F).toByte()
        out[1] = dx.coerceIn(-AXIS_LIMIT, AXIS_LIMIT).toByte()
        out[2] = dy.coerceIn(-AXIS_LIMIT, AXIS_LIMIT).toByte()
        out[3] = wheel.coerceIn(-AXIS_LIMIT, AXIS_LIMIT).toByte()
        out[4] = pan.coerceIn(-AXIS_LIMIT, AXIS_LIMIT).toByte()
    }

    /** Up to 6 simultaneously held keys (6KRO); extra keys are dropped. */
    fun keyboard(modifiers: Int, keys: Collection<Byte>): ByteArray {
        val report = ByteArray(HidConstants.KEYBOARD_REPORT_SIZE)
        encodeKeyboardInto(report, modifiers, keys)
        return report
    }

    fun encodeKeyboardInto(out: ByteArray, modifiers: Int, keys: Collection<Byte>) {
        out[0] = modifiers.toByte()
        out[1] = 0
        var i = 0
        for (key in keys) {
            if (i >= 6) break
            out[2 + i] = key
            i++
        }
        while (i < 6) {
            out[2 + i] = 0
            i++
        }
    }

    fun consumer(usage: Int): ByteArray {
        val out = ByteArray(HidConstants.CONSUMER_REPORT_SIZE)
        encodeConsumerInto(out, usage)
        return out
    }

    fun encodeConsumerInto(out: ByteArray, usage: Int) {
        out[0] = (usage and 0xFF).toByte()
        out[1] = ((usage shr 8) and 0xFF).toByte()
    }

    fun emptyReport(reportId: Byte): ByteArray = when (reportId) {
        HidConstants.REPORT_ID_MOUSE -> ByteArray(HidConstants.MOUSE_REPORT_SIZE)
        HidConstants.REPORT_ID_KEYBOARD -> ByteArray(HidConstants.KEYBOARD_REPORT_SIZE)
        HidConstants.REPORT_ID_CONSUMER -> ByteArray(HidConstants.CONSUMER_REPORT_SIZE)
        else -> ByteArray(0)
    }

    /**
     * Zero-allocation motion chunker. Spreads every axis evenly across the fewest 8-bit chunks
     * so fast diagonals stay diagonal and chunk sums always equal the exact input.
     */
    inline fun forEachMotionChunk(
        dx: Int,
        dy: Int,
        wheel: Int,
        pan: Int,
        action: (dx: Int, dy: Int, wheel: Int, pan: Int) -> Unit
    ) {
        val largest = max(max(abs(dx), abs(dy)), max(abs(wheel), abs(pan)))
        if (largest == 0) return
        val n = (largest + AXIS_LIMIT - 1) / AXIS_LIMIT
        if (n == 1) {
            action(dx, dy, wheel, pan)
            return
        }
        var i = 0
        while (i < n) {
            action(
                part(dx, i, n),
                part(dy, i, n),
                part(wheel, i, n),
                part(pan, i, n)
            )
            i++
        }
    }

    fun splitMotion(dx: Int, dy: Int, wheel: Int, pan: Int): List<MouseChunk> {
        val out = ArrayList<MouseChunk>()
        forEachMotionChunk(dx, dy, wheel, pan) { cx, cy, cw, cp ->
            out += MouseChunk(cx, cy, cw, cp)
        }
        return out
    }

    @PublishedApi
    internal fun part(total: Int, i: Int, n: Int): Int = total * (i + 1) / n - total * i / n
}
