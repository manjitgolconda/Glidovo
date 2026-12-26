package com.manjit.airlink.core.input

/**
 * Turns scroll distance (dp) into whole HID wheel/pan ticks, carrying fractional remainders
 * forward so slow two-finger scrolling never drops motion.
 */
class ScrollAccumulator(var dpPerTick: Float = 14f) {
    private var residual = 0f

    fun reset() {
        residual = 0f
    }

    fun add(dp: Float): Int {
        if (!dp.isFinite() || dpPerTick <= 0f) return 0
        residual += dp / dpPerTick
        val ticks = residual.toInt()
        residual -= ticks
        return ticks
    }
}
