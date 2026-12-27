package com.glidovo.remote.core.performance

import java.util.Arrays
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Fixed-size monotonic ring buffer for one latency stage (stores nanoseconds, zero hot-path alloc).
 */
class LatencyRingBuffer(private val capacity: Int = DEFAULT_CAPACITY) {
    private val samples = LongArray(capacity)
    private var writeIndex = 0
    private var count = 0

    @Synchronized
    fun record(durationNs: Long) {
        if (durationNs < 0L) return
        samples[writeIndex] = durationNs
        writeIndex = (writeIndex + 1) % capacity
        if (count < capacity) count++
    }

    @Synchronized
    fun reset() {
        writeIndex = 0
        count = 0
    }

    @Synchronized
    fun stats(): LatencyStats {
        if (count == 0) return LatencyStats.EMPTY
        val copy = samples.copyOf(count)
        Arrays.sort(copy)
        return LatencyStats(
            count = count,
            p50Us = percentile(copy, 0.50) / 1_000.0,
            p95Us = percentile(copy, 0.95) / 1_000.0,
            p99Us = percentile(copy, 0.99) / 1_000.0,
            maxUs = copy[count - 1] / 1_000.0
        )
    }

    private fun percentile(sorted: LongArray, p: Double): Double {
        if (sorted.isEmpty()) return 0.0
        val idx = ((sorted.size - 1) * p).toInt().coerceIn(0, sorted.size - 1)
        return sorted[idx].toDouble()
    }

    companion object {
        const val DEFAULT_CAPACITY = 512
    }
}

data class LatencyStats(
    val count: Int,
    val p50Us: Double,
    val p95Us: Double,
    val p99Us: Double,
    val maxUs: Double
) {
    companion object {
        val EMPTY = LatencyStats(0, 0.0, 0.0, 0.0, 0.0)
    }
}

/**
 * Snapshot of measured **application-side** metrics.
 *
 * NOTE: [reportSubmission] measures only the local Android `BluetoothHidDevice.sendReport()` call
 * duration. It does NOT measure over-the-air Bluetooth latency or Windows cursor rendering time.
 */
data class PerformanceSnapshot(
    val touchProcessing: LatencyStats,
    val gestureRecognition: LatencyStats,
    val reportGeneration: LatencyStats,
    val reportSubmission: LatencyStats,
    val reportInterval: LatencyStats,
    val inputEventsTotal: Long,
    val reportsSentTotal: Long,
    val reportsFailedTotal: Long,
    val reportsRetriedTotal: Long,
    val coalescedMotionTotal: Long,
    val currentQueueDepth: Int,
    val maxQueueDepth: Int,
    val inputEventsPerSec: Double,
    val reportsPerSec: Double
) {
    companion object {
        val EMPTY = PerformanceSnapshot(
            touchProcessing = LatencyStats.EMPTY,
            gestureRecognition = LatencyStats.EMPTY,
            reportGeneration = LatencyStats.EMPTY,
            reportSubmission = LatencyStats.EMPTY,
            reportInterval = LatencyStats.EMPTY,
            inputEventsTotal = 0L,
            reportsSentTotal = 0L,
            reportsFailedTotal = 0L,
            reportsRetriedTotal = 0L,
            coalescedMotionTotal = 0L,
            currentQueueDepth = 0,
            maxQueueDepth = 0,
            inputEventsPerSec = 0.0,
            reportsPerSec = 0.0
        )
    }
}

/**
 * Lightweight, debug-friendly performance instrumentation backed by `System.nanoTime()`.
 * Allocations happen only when [snapshot] is called (e.g., Diagnostics screen refresh or tests).
 */
class PerformanceMetrics(capacity: Int = LatencyRingBuffer.DEFAULT_CAPACITY) {

    @Volatile var enabled: Boolean = true

    private val touchProcessing = LatencyRingBuffer(capacity)
    private val gestureRecognition = LatencyRingBuffer(capacity)
    private val reportGeneration = LatencyRingBuffer(capacity)
    private val reportSubmission = LatencyRingBuffer(capacity)
    private val reportInterval = LatencyRingBuffer(capacity)

    private val inputEventsTotal = AtomicLong(0L)
    private val reportsSentTotal = AtomicLong(0L)
    private val reportsFailedTotal = AtomicLong(0L)
    private val reportsRetriedTotal = AtomicLong(0L)
    private val coalescedMotionTotal = AtomicLong(0L)
    private val currentQueueDepth = AtomicInteger(0)
    private val maxQueueDepth = AtomicInteger(0)

    private val lastMouseSubmitNs = AtomicLong(0L)

    // Rolling 1-second rate window (guarded lightly via synchronized)
    private val rateLock = Any()
    private var windowStartNs = System.nanoTime()
    private var windowInputs = 0L
    private var windowReports = 0L
    private var lastInputRate = 0.0
    private var lastReportRate = 0.0

    fun recordTouchProcessing(durationNs: Long) {
        if (!enabled) return
        touchProcessing.record(durationNs)
        inputEventsTotal.incrementAndGet()
        synchronized(rateLock) {
            rollWindowLocked(System.nanoTime())
            windowInputs++
        }
    }

    fun recordGestureRecognition(durationNs: Long) {
        if (!enabled) return
        gestureRecognition.record(durationNs)
    }

    fun recordReportGeneration(durationNs: Long) {
        if (!enabled) return
        reportGeneration.record(durationNs)
    }

    fun recordReportSubmission(durationNs: Long, isMouseReport: Boolean, succeeded: Boolean, nowNs: Long = System.nanoTime()) {
        if (!enabled) return
        reportSubmission.record(durationNs)
        if (succeeded) {
            reportsSentTotal.incrementAndGet()
            if (isMouseReport) {
                val prev = lastMouseSubmitNs.getAndSet(nowNs)
                if (prev > 0L && nowNs > prev) {
                    reportInterval.record(nowNs - prev)
                }
            }
            synchronized(rateLock) {
                rollWindowLocked(nowNs)
                windowReports++
            }
        } else {
            reportsFailedTotal.incrementAndGet()
        }
    }

    fun recordRetry() {
        if (!enabled) return
        reportsRetriedTotal.incrementAndGet()
    }

    fun recordCoalescedMotion() {
        if (!enabled) return
        coalescedMotionTotal.incrementAndGet()
    }

    fun updateQueueDepth(depth: Int) {
        if (!enabled) return
        currentQueueDepth.set(depth)
        while (true) {
            val prev = maxQueueDepth.get()
            if (depth <= prev || maxQueueDepth.compareAndSet(prev, depth)) break
        }
    }

    fun snapshot(nowNs: Long = System.nanoTime()): PerformanceSnapshot {
        val inRate: Double
        val outRate: Double
        synchronized(rateLock) {
            rollWindowLocked(nowNs)
            val elapsedS = ((nowNs - windowStartNs).coerceAtLeast(1L)) / 1_000_000_000.0
            inRate = if (elapsedS >= 0.2) windowInputs / elapsedS else lastInputRate
            outRate = if (elapsedS >= 0.2) windowReports / elapsedS else lastReportRate
        }
        return PerformanceSnapshot(
            touchProcessing = touchProcessing.stats(),
            gestureRecognition = gestureRecognition.stats(),
            reportGeneration = reportGeneration.stats(),
            reportSubmission = reportSubmission.stats(),
            reportInterval = reportInterval.stats(),
            inputEventsTotal = inputEventsTotal.get(),
            reportsSentTotal = reportsSentTotal.get(),
            reportsFailedTotal = reportsFailedTotal.get(),
            reportsRetriedTotal = reportsRetriedTotal.get(),
            coalescedMotionTotal = coalescedMotionTotal.get(),
            currentQueueDepth = currentQueueDepth.get(),
            maxQueueDepth = maxQueueDepth.get(),
            inputEventsPerSec = inRate,
            reportsPerSec = outRate
        )
    }

    fun reset() {
        touchProcessing.reset()
        gestureRecognition.reset()
        reportGeneration.reset()
        reportSubmission.reset()
        reportInterval.reset()
        inputEventsTotal.set(0L)
        reportsSentTotal.set(0L)
        reportsFailedTotal.set(0L)
        reportsRetriedTotal.set(0L)
        coalescedMotionTotal.set(0L)
        currentQueueDepth.set(0)
        maxQueueDepth.set(0)
        lastMouseSubmitNs.set(0L)
        synchronized(rateLock) {
            windowStartNs = System.nanoTime()
            windowInputs = 0L
            windowReports = 0L
            lastInputRate = 0.0
            lastReportRate = 0.0
        }
    }

    private fun rollWindowLocked(nowNs: Long) {
        val elapsedNs = nowNs - windowStartNs
        if (elapsedNs >= ONE_SECOND_NS) {
            val elapsedS = elapsedNs / 1_000_000_000.0
            lastInputRate = windowInputs / elapsedS
            lastReportRate = windowReports / elapsedS
            windowStartNs = nowNs
            windowInputs = 0L
            windowReports = 0L
        }
    }

    companion object {
        private const val ONE_SECOND_NS = 1_000_000_000L
    }
}
