package com.glidovo.remote

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.glidovo.remote.core.hid.HidKeyCodes
import com.glidovo.remote.core.input.PerformanceProfile
import com.glidovo.remote.core.input.PointerMode
import com.glidovo.remote.core.input.SmoothingMode
import com.glidovo.remote.core.sensors.AirMouseActivationMode
import com.glidovo.remote.core.sensors.GyroFilterMode
import com.glidovo.remote.core.settings.CustomShortcut
import com.glidovo.remote.core.settings.SettingsRepository
import com.glidovo.remote.core.settings.ShortcutAction
import com.glidovo.remote.core.settings.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsRepositoryTest {

    @Test
    fun `persists and reloads all Glidovo settings including custom shortcuts`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo1 = SettingsRepository(context)
        val shortcut = CustomShortcut("sc-1", "Terminal", HidKeyCodes.MOD_LEFT_CTRL.toInt() or HidKeyCodes.MOD_LEFT_ALT.toInt(), HidKeyCodes.KEY_T)
        val custom = UserSettings(
            performanceProfile = PerformanceProfile.ULTRA_RESPONSIVE,
            mouseSensitivity = 2.1f,
            mouseSensitivityY = 1.6f,
            independentAxisSensitivity = true,
            pointerMode = PointerMode.HIGH_SPEED,
            smoothingMode = SmoothingMode.OFF,
            deadZoneDp = 0.08f,
            doubleTapWindowMs = 0L,
            longPressMs = 400L,
            longPressRightClick = true,
            pinchToZoom = false,
            palmRejection = true,
            fourFingerTapAction = ShortcutAction.TASK_VIEW,
            gyroFilterMode = GyroFilterMode.EMA,
            gyroDeadZoneRadS = 0.05f,
            airMouseActivationMode = AirMouseActivationMode.HOLD,
            showDotGrid = false,
            reducedEffects = true,
            snippets = listOf("git status", "hello@glidovo"),
            customShortcuts = listOf(shortcut),
            onboardingDone = true,
            lastConnectedDeviceAddress = "AA:BB:CC:DD:EE:FF",
            dismissedUpdateTag = "v1.1.2",
            lastUpdateCheckMs = 1_735_000_000_000L
        )
        repo1.updateSettings(custom)

        val repo2 = SettingsRepository(context)
        val loaded = repo2.settings.value
        assertEquals(PerformanceProfile.ULTRA_RESPONSIVE, loaded.performanceProfile)
        assertEquals(2.1f, loaded.mouseSensitivity, 0.001f)
        assertEquals(1.6f, loaded.mouseSensitivityY, 0.001f)
        assertTrue(loaded.independentAxisSensitivity)
        assertEquals(PointerMode.HIGH_SPEED, loaded.pointerMode)
        assertEquals(SmoothingMode.OFF, loaded.smoothingMode)
        assertEquals(0.08f, loaded.deadZoneDp, 0.001f)
        assertEquals(0L, loaded.doubleTapWindowMs)
        assertEquals(400L, loaded.longPressMs)
        assertTrue(loaded.longPressRightClick)
        assertEquals(false, loaded.pinchToZoom)
        assertEquals(ShortcutAction.TASK_VIEW, loaded.fourFingerTapAction)
        assertEquals(GyroFilterMode.EMA, loaded.gyroFilterMode)
        assertEquals(AirMouseActivationMode.HOLD, loaded.airMouseActivationMode)
        assertEquals(false, loaded.showDotGrid)
        assertTrue(loaded.reducedEffects)
        assertEquals(listOf("git status", "hello@glidovo"), loaded.snippets)
        assertEquals(listOf(shortcut), loaded.customShortcuts)
        assertEquals("AA:BB:CC:DD:EE:FF", loaded.lastConnectedDeviceAddress)
        assertEquals("v1.1.2", loaded.dismissedUpdateTag)
        assertEquals(1_735_000_000_000L, loaded.lastUpdateCheckMs)

        // Reset preserves snippets, custom shortcuts, onboardingDone, and last host address,
        // and clears update popup throttle/dismissal state.
        repo2.resetToDefaults()
        val afterReset = repo2.settings.value
        assertEquals(PerformanceProfile.BALANCED, afterReset.performanceProfile)
        assertEquals(SmoothingMode.OFF, afterReset.smoothingMode)
        assertEquals(listOf("git status", "hello@glidovo"), afterReset.snippets)
        assertEquals(listOf(shortcut), afterReset.customShortcuts)
        assertEquals("AA:BB:CC:DD:EE:FF", afterReset.lastConnectedDeviceAddress)
        assertEquals(null, afterReset.dismissedUpdateTag)
        assertEquals(0L, afterReset.lastUpdateCheckMs)
        assertTrue(afterReset.onboardingDone)
    }
}
