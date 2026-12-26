package com.manjit.airlink

import com.manjit.airlink.core.sensors.DisplayRotation
import com.manjit.airlink.core.sensors.GyroFilterMode
import com.manjit.airlink.core.sensors.GyroPointer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GyroPointerV2Test {

    private val stepNs = 5_000_000L // 200 Hz

    private fun sweep(pointer: GyroPointer, pitch: Float, yaw: Float, events: Int): Pair<Int, Int> {
        var x = 0
        var y = 0
        var t = 1_000_000_000L
        pointer.process(0f, 0f, t)
        repeat(events) {
            t += stepNs
            val out = pointer.process(pitch, yaw, t)
            x += out.dx
            y += out.dy
        }
        return x to y
    }

    @Test
    fun `resting hand inside the dead zone does not move the cursor`() {
        val (x, y) = sweep(GyroPointer().apply { filterMode = GyroFilterMode.OFF }, pitch = 0.02f, yaw = -0.03f, events = 400)
        assertEquals(0, x)
        assertEquals(0, y)
    }

    @Test
    fun `turning left moves cursor left and tilting up moves cursor up`() {
        val (x, y) = sweep(GyroPointer(), pitch = 0.8f, yaw = 0.8f, events = 100)
        assertTrue("x=$x", x < 0)
        assertTrue("y=$y", y < 0)
    }

    @Test
    fun `slow sweeps accumulate sub-count motion`() {
        val (x, _) = sweep(
            GyroPointer().apply { filterMode = GyroFilterMode.OFF; autoBiasEnabled = false },
            pitch = 0f, yaw = -0.1f, events = 400
        )
        assertTrue("x=$x", x in 110..125)
    }

    @Test
    fun `manual calibration learns and cancels constant gyro drift`() {
        val p = GyroPointer().apply {
            filterMode = GyroFilterMode.OFF
            autoBiasEnabled = false
        }
        p.startCalibration(sampleCount = 40)
        var t = 0L
        repeat(40) {
            t += stepNs
            p.process(0.08f, -0.06f, t)
        }
        assertFalse(p.isCalibrating)
        assertEquals(0.08f, p.biasX, 0.001f)
        assertEquals(-0.06f, p.biasY, 0.001f)

        var moved = 0
        repeat(100) {
            t += stepNs
            val out = p.process(0.08f, -0.06f, t)
            moved += abs(out.dx) + abs(out.dy)
        }
        assertEquals(0, moved)
    }

    @Test
    fun `One Euro and EMA filters suppress 8 Hz hand tremor better than raw`() {
        fun tremorEnergy(mode: GyroFilterMode): Int {
            val p = GyroPointer().apply { filterMode = mode; autoBiasEnabled = false; deadZoneRadS = 0f }
            var t = 0L
            p.process(0f, 0f, t)
            var total = 0
            repeat(400) { i ->
                t += stepNs
                val tSec = i * 0.005f
                val tremor = 0.45f * kotlin.math.sin(2.0 * kotlin.math.PI * 8.0 * tSec).toFloat()
                total += abs(p.process(0f, tremor, t).dx)
            }
            return total
        }
        val raw = tremorEnergy(GyroFilterMode.OFF)
        val oneEuro = tremorEnergy(GyroFilterMode.ONE_EURO)
        val ema = tremorEnergy(GyroFilterMode.EMA)
        assertTrue("Expected raw tremor energy > 0, got raw=$raw", raw > 50)
        assertTrue("oneEuro=$oneEuro raw=$raw", oneEuro < raw)
        assertTrue("ema=$ema raw=$raw", ema < raw)
    }

    @Test
    fun `orientation compensation remaps axes cleanly across all 4 rotations`() {
        assertEquals(1f to 3f, GyroPointer.remapForRotation(1f, 2f, 3f, DisplayRotation.ROTATION_0))
        assertEquals(-2f to 3f, GyroPointer.remapForRotation(1f, 2f, 3f, DisplayRotation.ROTATION_90))
        assertEquals(-1f to 3f, GyroPointer.remapForRotation(1f, 2f, 3f, DisplayRotation.ROTATION_180))
        assertEquals(2f to 3f, GyroPointer.remapForRotation(1f, 2f, 3f, DisplayRotation.ROTATION_270))
    }

    @Test
    fun `invalid NaN and long sensor gaps do not cause jumps`() {
        val pointer = GyroPointer().apply { filterMode = GyroFilterMode.OFF }
        pointer.process(0f, 0f, 0L)
        assertEquals(0, pointer.process(Float.NaN, 1f, stepNs).dx)
        val out = pointer.process(0f, -2f, 3_000_000_000L)
        assertTrue("dx=${out.dx}", out.dx < 200)
    }
}
