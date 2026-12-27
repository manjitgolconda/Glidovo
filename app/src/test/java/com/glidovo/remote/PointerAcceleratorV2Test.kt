package com.glidovo.remote

import com.glidovo.remote.core.hid.HidKeyCodes
import com.glidovo.remote.core.input.PerformanceProfile
import com.glidovo.remote.core.input.PointerAccelerator
import com.glidovo.remote.core.input.PointerMode
import com.glidovo.remote.core.input.ScrollAccumulator
import com.glidovo.remote.core.input.SmoothingMode
import com.glidovo.remote.core.input.TextDiff
import com.glidovo.remote.core.settings.HostCommand
import com.glidovo.remote.core.settings.HostOs
import com.glidovo.remote.core.settings.ShortcutAction
import com.glidovo.remote.core.settings.commandFor
import com.glidovo.remote.core.settings.describe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PointerAcceleratorV2Test {

    private fun linear() = PointerAccelerator().apply {
        sensitivity = 1f
        acceleration = 1f
        pointerMode = PointerMode.LINEAR
        smoothingMode = SmoothingMode.OFF
    }

    @Test
    fun `slow sub-count motion is accumulated, not truncated`() {
        val acc = linear()
        var total = 0
        var t = 0L
        repeat(200) {
            t += 8
            total += acc.process(0.3f, 0f, t).dx
        }
        assertEquals(120, total)
    }

    @Test
    fun `linear mode is independent of event rate`() {
        fun run(stepDp: Float, stepMs: Long, events: Int): Int {
            val acc = linear()
            var t = 0L
            var sum = 0
            repeat(events) {
                t += stepMs
                sum += acc.process(stepDp, 0f, t).dx
            }
            return sum
        }
        val at60 = run(1.6f, 16, 60)
        val at240 = run(0.4f, 4, 240)
        assertTrue("60Hz=$at60 240Hz=$at240", abs(at60 - at240) <= 1)
    }

    @Test
    fun `independent X and Y sensitivity scale axes separately`() {
        val acc = linear().apply {
            sensitivityX = 2f
            sensitivityY = 0.5f
        }
        val out = acc.process(10f, 10f, 8L)
        assertEquals(40, out.dx)
        assertEquals(10, out.dy)
    }

    @Test
    fun `acceleration boosts fast strokes more than slow ones`() {
        val acc = PointerAccelerator().apply {
            acceleration = 1.5f
            pointerMode = PointerMode.ACCELERATED
        }
        val slowGain = acc.gainFor(0.1f)
        val fastGain = acc.gainFor(2f)
        assertTrue(fastGain > slowGain * 2f)
        assertTrue(acc.gainFor(0.0f) < 1f)
    }

    @Test
    fun `precision mode stays strictly below 1x gain and high speed boosts above linear`() {
        val acc = PointerAccelerator().apply {
            pointerMode = PointerMode.PRECISION
            precisionScale = 0.65f
        }
        assertEquals(0.65f, acc.gainFor(2.0f), 0.001f)

        acc.pointerMode = PointerMode.HIGH_SPEED
        assertTrue(acc.gainFor(1.5f) > 2.0f)
    }

    @Test
    fun `resting finger noise is gated out and NaN inputs are ignored`() {
        val acc = PointerAccelerator().apply {
            sensitivity = 3f
            deadZoneDp = 0.18f
        }
        var t = 0L
        var moved = 0
        repeat(100) { i ->
            t += 8
            val wobble = if (i % 2 == 0) 0.1f else -0.1f
            val out = acc.process(wobble, -wobble, t)
            moved += abs(out.dx) + abs(out.dy)
        }
        assertEquals(0, moved)
        assertEquals(PointerAccelerator.ZERO, acc.process(Float.NaN, 1f, 900L))
        assertEquals(PointerAccelerator.ZERO, acc.process(1f, Float.POSITIVE_INFINITY, 908L))
    }

    @Test
    fun `all four performance profiles configure distinct valid settings`() {
        assertEquals(4, PerformanceProfile.entries.size)
        assertTrue(PerformanceProfile.ULTRA_RESPONSIVE.motionIntervalMs < PerformanceProfile.BALANCED.motionIntervalMs)
        assertTrue(PerformanceProfile.BATTERY_SAVER.motionIntervalMs > PerformanceProfile.BALANCED.motionIntervalMs)
        assertEquals(1.0f, PerformanceProfile.PRECISION.defaultAcceleration, 0.001f)
    }

    @Test
    fun `scroll ticks carry the remainder`() {
        val scroll = ScrollAccumulator(dpPerTick = 10f)
        var ticks = 0
        repeat(25) { ticks += scroll.add(2f) }
        assertEquals(5, ticks)
        repeat(10) { ticks += scroll.add(-3f) }
        assertEquals(2, ticks)
        assertEquals(0, scroll.add(Float.NaN))
    }

    @Test
    fun `text diff handles appends, deletions and replacements`() {
        assertEquals("o", TextDiff.keystrokes("hell", "hello"))
        assertEquals("\b\b", TextDiff.keystrokes("hello", "hel"))
        assertEquals("\b\bhe ", TextDiff.keystrokes("teh", "the "))
        assertEquals("", TextDiff.keystrokes("same", "same"))
    }

    @Test
    fun `shortcuts adapt to the host OS`() {
        val ctrl = HidKeyCodes.MOD_LEFT_CTRL.toInt()
        val gui = HidKeyCodes.MOD_LEFT_GUI.toInt()
        assertEquals(HostCommand.Key(ctrl, HidKeyCodes.KEY_C), HostOs.WINDOWS.commandFor(ShortcutAction.COPY))
        assertEquals(HostCommand.Key(gui, HidKeyCodes.KEY_C), HostOs.MAC.commandFor(ShortcutAction.COPY))
        assertTrue(HostOs.ANDROID.commandFor(ShortcutAction.SHOW_DESKTOP) is HostCommand.Consumer)
        assertNull(HostOs.ANDROID.commandFor(ShortcutAction.LOCK_SCREEN))
        assertEquals("Ctrl + C", HostOs.WINDOWS.describe(ShortcutAction.COPY))
        assertEquals("⌘ C", HostOs.MAC.describe(ShortcutAction.COPY))
        assertEquals("Win + D", HostOs.WINDOWS.describe(ShortcutAction.SHOW_DESKTOP))
    }
}
