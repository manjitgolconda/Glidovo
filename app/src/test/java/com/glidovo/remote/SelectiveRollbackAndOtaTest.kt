package com.glidovo.remote

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.glidovo.remote.core.hid.HidConstants
import com.glidovo.remote.core.hid.HidMouseButtons
import com.glidovo.remote.core.hid.HidReportSender
import com.glidovo.remote.core.hid.HidReports
import com.glidovo.remote.core.input.PerformanceProfile
import com.glidovo.remote.core.input.PointerAccelerator
import com.glidovo.remote.core.input.PointerMode
import com.glidovo.remote.core.input.SmoothingMode
import com.glidovo.remote.core.performance.PerformanceMetrics
import com.glidovo.remote.core.settings.SettingsRepository
import com.glidovo.remote.core.update.GlidovoUpdateChecker
import com.glidovo.remote.core.update.ReleaseInfo
import com.glidovo.remote.core.update.UpdateCheckResult
import com.glidovo.remote.features.about.UpdateAvailableDialog
import com.glidovo.remote.ui.theme.GlidovoTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SelectiveRollbackAndOtaTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun `restored default SmoothingMode OFF eliminates step-response lag vs ADAPTIVE_LIGHT`() {
        assertEquals(SmoothingMode.OFF, PerformanceProfile.BALANCED.smoothingMode)
        assertEquals(SmoothingMode.OFF, PerformanceProfile.PRECISION.smoothingMode)

        fun measureFirstStep(mode: SmoothingMode): Pair<Int, Int> {
            val acc = PointerAccelerator().apply {
                sensitivity = 1.0f
                acceleration = 1.0f
                pointerMode = PointerMode.LINEAR
                smoothingMode = mode
            }
            // Establish steady rightward slow/medium movement (2 dp / 8 ms = 0.25 dp/ms), then suddenly reverse left.
            var t = 0L
            repeat(5) {
                t += 8L
                acc.process(2f, 0f, t)
            }
            t += 8L
            val reversal1 = acc.process(-2f, 0f, t).dx
            t += 8L
            val reversal2 = acc.process(-2f, 0f, t).dx
            return reversal1 to reversal2
        }

        val (off1, off2) = measureFirstStep(SmoothingMode.OFF)
        val (ema1, ema2) = measureFirstStep(SmoothingMode.ADAPTIVE_LIGHT)
        println("STEP_REVERSAL_COMPARE: OFF=($off1,$off2) ADAPTIVE_LIGHT=($ema1,$ema2)")

        // Zero-lag linear mode sends full -4 counts on frame 1 of reversal.
        assertEquals(-4, off1)
        assertEquals(-4, off2)
        // Legacy ADAPTIVE_LIGHT attenuates/blends with the previous rightward delta.
        assertTrue("Expected ADAPTIVE_LIGHT lag on reversal frame 1: ema1=$ema1", ema1 > off1)
    }

    @Test
    fun `hot path throughput comparison with metrics disabled vs enabled`() {
        val buf = ByteArray(HidConstants.MOUSE_REPORT_SIZE)
        fun runBatch(enableMetrics: Boolean): Double {
            val metrics = PerformanceMetrics(capacity = 512).apply { enabled = enableMetrics }
            val acc = PointerAccelerator().apply {
                sensitivity = 1.3f
                acceleration = 1.25f
                pointerMode = PointerMode.ACCELERATED
                smoothingMode = SmoothingMode.OFF
            }
            // Warm-up
            repeat(2_000) { i ->
                val out = acc.process(2.5f, if (i % 2 == 0) 1.0f else -0.5f, i * 4L)
                HidReports.encodeMouseInto(buf, 0, out.dx, out.dy, 0, 0)
            }
            acc.reset()
            val startNs = System.nanoTime()
            repeat(10_000) { i ->
                val out = if (metrics.enabled) {
                    val t0 = System.nanoTime()
                    val r = acc.process(2.5f, if (i % 2 == 0) 1.0f else -0.5f, i * 4L)
                    metrics.recordTouchProcessing(System.nanoTime() - t0)
                    r
                } else {
                    acc.process(2.5f, if (i % 2 == 0) 1.0f else -0.5f, i * 4L)
                }
                if (out.dx != 0 || out.dy != 0) {
                    if (metrics.enabled) {
                        val g0 = System.nanoTime()
                        HidReports.encodeMouseInto(buf, 0, out.dx, out.dy, 0, 0)
                        metrics.recordReportGeneration(System.nanoTime() - g0)
                    } else {
                        HidReports.encodeMouseInto(buf, 0, out.dx, out.dy, 0, 0)
                    }
                }
            }
            val elapsedNs = System.nanoTime() - startNs
            return elapsedNs / 1_000_000.0
        }

        val disabledMs = runBatch(enableMetrics = false)
        val enabledMs = runBatch(enableMetrics = true)
        println(
            "HOT_PATH_10K_COMPARE: metricsOff=${"%.3f".format(disabledMs)}ms " +
                "(${"%.3f".format(disabledMs * 100)}us/1k) " +
                "metricsOn=${"%.3f".format(enabledMs)}ms " +
                "(${"%.3f".format(enabledMs * 100)}us/1k)"
        )
        assertTrue(disabledMs > 0.0 && enabledMs > 0.0)
    }

    @Test
    fun `one-time migration resets legacy ADAPTIVE_LIGHT to OFF and preserves OTA settings`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("glidovo_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear()
            .putString("smoothing_mode", SmoothingMode.ADAPTIVE_LIGHT.name)
            .putFloat("mouse_sensitivity", 1.8f)
            .putString("last_device_address", "11:22:33:44:55:66")
            .putString("dismissed_update_tag", "v1.2.1")
            .putLong("last_update_check_ms", 1_735_000_123_000L)
            .commit()

        val repo1 = SettingsRepository(context)
        val migrated = repo1.settings.value
        assertEquals(SmoothingMode.OFF, migrated.smoothingMode)
        assertEquals(1.8f, migrated.mouseSensitivity, 0.001f)
        assertEquals("11:22:33:44:55:66", migrated.lastConnectedDeviceAddress)
        assertEquals("v1.2.1", migrated.dismissedUpdateTag)
        assertEquals(1_735_000_123_000L, migrated.lastUpdateCheckMs)

        // Post-migration explicit user choice MUST be respected.
        repo1.updateSettings(migrated.copy(smoothingMode = SmoothingMode.ADAPTIVE_LIGHT))
        val repo2 = SettingsRepository(context)
        assertEquals(SmoothingMode.ADAPTIVE_LIGHT, repo2.settings.value.smoothingMode)
    }

    @Test
    fun `preserved UpdateAvailableDialog renders metadata and triggers all callbacks`() {
        var downloads = 0
        var laters = 0
        var skips = 0
        val release = ReleaseInfo(
            tagName = "v1.2.1",
            name = "Glidovo v1.2.1",
            notes = "• Restored zero-lag cursor response.\n• Preserved OTA popup.",
            publishedAt = "2026-12-27",
            downloadUrl = "https://github.com/manjitgolconda/Glidovo/releases/latest/download/Glidovo.apk",
            htmlUrl = "https://github.com/manjitgolconda/Glidovo/releases/tag/v1.2.1",
            assetSizeBytes = 2_800_000L
        )
        composeTestRule.setContent {
            GlidovoTheme {
                UpdateAvailableDialog(
                    release = release,
                    currentVersion = "1.2.0",
                    onDownload = { downloads++ },
                    onLater = { laters++ },
                    onSkip = { skips++ }
                )
            }
        }
        composeTestRule.onNodeWithTag("update_available_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Update Available").assertIsDisplayed()
        composeTestRule.onNodeWithText("v1.2.0 → v1.2.1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("update_dialog_download").performClick()
        composeTestRule.onNodeWithTag("update_dialog_later").performClick()
        composeTestRule.onNodeWithTag("update_dialog_skip").performClick()
        assertEquals(1, downloads)
        assertEquals(1, laters)
        assertEquals(1, skips)
    }

    @Test
    fun `concurrent OTA JSON parse on IO dispatcher never blocks cursor HID pipeline`() = runBlocking {
        val mouseReports = AtomicInteger(0)
        val lastButtons = AtomicInteger(-1)
        val metrics = PerformanceMetrics().apply { enabled = false }
        val sender = HidReportSender(
            transport = object : HidReportSender.Transport {
                override fun isReady(): Boolean = true
                override fun send(reportId: Byte, data: ByteArray): Boolean {
                    if (reportId == HidConstants.REPORT_ID_MOUSE) {
                        mouseReports.incrementAndGet()
                        lastButtons.set(data[0].toInt())
                    }
                    return true
                }
            },
            metrics = metrics
        )
        try {
            val looper = shadowOf(sender.txLooper)
            val otaJob = async(Dispatchers.IO) {
                val payload = """{"tag_name":"v1.3.0","name":"Glidovo v1.3.0","body":"Test","published_at":"2026-12-28T00:00:00Z","draft":false,"prerelease":false,"assets":[{"name":"Glidovo.apk","size":2700000,"browser_download_url":"https://github.com/manjitgolconda/Glidovo/releases/download/v1.3.0/Glidovo.apk"}]}"""
                GlidovoUpdateChecker.parseReleaseJson(payload, "1.2.0")
            }

            val acc = PointerAccelerator().apply {
                sensitivity = 1.3f
                smoothingMode = SmoothingMode.OFF
            }
            repeat(500) { i ->
                val out = acc.process(3f, -1f, i * 4L)
                if (out.dx != 0 || out.dy != 0) sender.move(out.dx, out.dy)
                if (i % 100 == 0) sender.click(HidMouseButtons.LEFT.toInt(), 1)
                looper.idleFor(4, TimeUnit.MILLISECONDS)
            }
            looper.idleFor(100, TimeUnit.MILLISECONDS)

            val result = otaJob.await()
            assertTrue(result is UpdateCheckResult.UpdateAvailable)
            assertTrue("Expected mouse reports sent > 50, got ${mouseReports.get()}", mouseReports.get() > 50)
            assertEquals("No mouse button stuck after concurrent OTA work", 0, lastButtons.get())
        } finally {
            sender.shutdown()
        }
    }
}
