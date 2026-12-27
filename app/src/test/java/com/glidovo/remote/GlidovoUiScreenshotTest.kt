package com.glidovo.remote

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.glidovo.remote.core.bluetooth.BluetoothDiagnostics
import com.glidovo.remote.core.bluetooth.HidConnectionState
import com.glidovo.remote.core.hid.HidKeyCodes
import com.glidovo.remote.core.performance.LatencyStats
import com.glidovo.remote.core.performance.PerformanceSnapshot
import com.glidovo.remote.core.settings.CustomShortcut
import com.glidovo.remote.core.settings.HostOs
import com.glidovo.remote.core.settings.UserSettings
import com.glidovo.remote.core.transport.ConnectionMode
import com.glidovo.remote.core.transport.TransportMetrics
import com.glidovo.remote.core.update.ReleaseInfo
import com.glidovo.remote.core.wifi.DiscoveredDesktop
import com.glidovo.remote.core.wifi.WifiConnectionState
import com.glidovo.remote.features.system.SystemControlsScreen
import com.glidovo.remote.features.wifi.WifiConnectionScreen
import com.glidovo.remote.features.about.AboutGlidovoScreen
import com.glidovo.remote.features.about.LegalInformationScreen
import com.glidovo.remote.features.about.PrivacyPolicyScreen
import com.glidovo.remote.features.about.UpdateAvailableDialog
import com.glidovo.remote.features.airmouse.AirMouseScreen
import com.glidovo.remote.features.devices.ConnectionStatusBar
import com.glidovo.remote.features.diagnostics.DiagnosticsScreen
import com.glidovo.remote.features.gestures.GestureConfigScreen
import com.glidovo.remote.features.keyboard.FullKeyboardScreen
import com.glidovo.remote.features.keyboard.RemoteKeyboardSheet
import com.glidovo.remote.features.media.MediaRemoteScreen
import com.glidovo.remote.features.settings.SettingsScreen
import com.glidovo.remote.features.shortcuts.ShortcutEditorScreen
import com.glidovo.remote.features.touchpad.MouseButtonsBar
import com.glidovo.remote.features.touchpad.TouchpadView
import com.glidovo.remote.ui.components.WelcomeScreen
import com.glidovo.remote.ui.screens.MoreScreen
import com.glidovo.remote.ui.theme.GlidovoTheme
import com.glidovo.remote.ui.theme.DarkBackground
import com.glidovo.remote.viewmodel.ModifierState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class GlidovoUiScreenshotTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun welcome_screen_renders() {
        composeTestRule.setContent {
            GlidovoTheme {
                Box(Modifier.fillMaxSize().background(DarkBackground)) {
                    WelcomeScreen(onGetStarted = {})
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/glidovo-screenshots/welcome.png")
    }

    @Test
    fun touchpad_screen_renders() {
        composeTestRule.setContent {
            GlidovoTheme {
                Column(Modifier.fillMaxSize().background(DarkBackground)) {
                    ConnectionStatusBar(
                        connectionState = HidConnectionState.ReadyToConnect,
                        isKeyboardOpen = false,
                        onToggleKeyboard = {},
                        onOpenSettings = {},
                        onOpenDevicePicker = {},
                        onOpenMedia = {},
                        onRetry = {}
                    )
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 4.dp)) {
                        TouchpadView(
                            isConnected = false,
                            isDragLockActive = false,
                            isTapDragActive = false,
                            tapToClick = true,
                            tapToDrag = true,
                            scrollInertia = true,
                            onPointerDown = {},
                            onPointerMove = { _, _, _ -> },
                            onScroll = { _, _ -> },
                            onTap = { _, _ -> },
                            onTapDrag = {},
                            onSwipe = {},
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.height(8.dp))
                        MouseButtonsBar(
                            leftHandedMode = false,
                            isDragLockActive = false,
                            onSlotPress = { _, _ -> },
                            onMiddleClick = {},
                            onWheelScroll = {},
                            onToggleDragLock = {}
                        )
                    }
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/glidovo-screenshots/touchpad.png")
    }

    @Test
    fun keyboard_sheet_windows_renders() {
        composeTestRule.setContent {
            GlidovoTheme {
                Box(Modifier.fillMaxSize().background(DarkBackground).padding(12.dp), contentAlignment = Alignment.BottomCenter) {
                    RemoteKeyboardSheet(
                        modifierState = ModifierState(oneShot = 0x01),
                        capsLockOn = false,
                        hostOs = HostOs.WINDOWS,
                        onToggleModifier = {},
                        onLockModifier = {},
                        onClearModifiers = {},
                        onSendKey = { _, _ -> },
                        onSendConsumerKey = {},
                        onShortcut = {},
                        onSendText = { _, _ -> },
                        onStreamText = { _, _ -> },
                        onTypeClipboard = {},
                        onExpand = {},
                        onClose = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/glidovo-screenshots/keyboard_sheet.png")
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land")
    fun full_keyboard_landscape_renders() {
        composeTestRule.setContent {
            GlidovoTheme {
                FullKeyboardScreen(
                    connectionState = HidConnectionState.ReadyToConnect,
                    modifierState = ModifierState(oneShot = 0x02),
                    capsLockOn = false,
                    hostOs = HostOs.WINDOWS,
                    showTouchpad = true,
                    onToggleTouchpad = {},
                    onToggleModifier = {},
                    onLockModifier = {},
                    onSendKey = { _, _ -> },
                    onClose = {},
                    touchpad = { modifier ->
                        TouchpadView(
                            isConnected = false,
                            isDragLockActive = false,
                            isTapDragActive = false,
                            tapToClick = true,
                            tapToDrag = true,
                            scrollInertia = true,
                            onPointerDown = {},
                            onPointerMove = { _, _, _ -> },
                            onScroll = { _, _ -> },
                            onTap = { _, _ -> },
                            onTapDrag = {},
                            onSwipe = {},
                            modifier = modifier
                        )
                    }
                )
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/glidovo-screenshots/full_keyboard_land.png")
    }

    @Test
    fun media_remote_renders() {
        composeTestRule.setContent {
            GlidovoTheme {
                Box(Modifier.fillMaxSize().background(DarkBackground)) {
                    MediaRemoteScreen(
                        connectionState = HidConnectionState.ReadyToConnect,
                        hostOs = HostOs.WINDOWS,
                        onSendKey = { _, _ -> },
                        onSendConsumerKey = {},
                        onShortcut = {},
                        onBack = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/glidovo-screenshots/media_remote.png")
    }

    @Test
    fun settings_screen_renders() {
        composeTestRule.setContent {
            GlidovoTheme {
                Box(Modifier.fillMaxSize().background(DarkBackground)) {
                    SettingsScreen(
                        settings = UserSettings(),
                        onUpdate = {},
                        onReset = {},
                        onOpenHelp = {},
                        onBack = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/glidovo-screenshots/settings.png")
    }

    @Test
    fun air_mouse_screen_renders() {
        composeTestRule.setContent {
            GlidovoTheme {
                Box(Modifier.fillMaxSize().background(DarkBackground)) {
                    AirMouseScreen(
                        isAvailable = true,
                        isConnected = true,
                        isActive = true,
                        isCalibrating = false,
                        settings = UserSettings(),
                        onToggleActive = {},
                        onSetActive = {},
                        onRecenter = {},
                        onCalibrate = {},
                        onClick = {},
                        onShortcut = {},
                        onUpdateSettings = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/glidovo-screenshots/air_mouse.png")
    }

    @Test
    fun diagnostics_screen_renders() {
        val sample = PerformanceSnapshot(
            touchProcessing = LatencyStats(100, 0.1, 0.2, 0.4, 0.8),
            gestureRecognition = LatencyStats(100, 0.3, 0.5, 0.9, 1.4),
            reportGeneration = LatencyStats(100, 0.05, 0.1, 0.2, 0.3),
            reportSubmission = LatencyStats(100, 80.0, 140.0, 220.0, 350.0),
            reportInterval = LatencyStats(99, 8000.0, 8500.0, 9100.0, 10200.0),
            inputEventsTotal = 1000L,
            reportsSentTotal = 800L,
            reportsFailedTotal = 0L,
            reportsRetriedTotal = 1L,
            coalescedMotionTotal = 200L,
            currentQueueDepth = 0,
            maxQueueDepth = 4,
            inputEventsPerSec = 120.0,
            reportsPerSec = 118.0
        )
        composeTestRule.setContent {
            GlidovoTheme {
                Box(Modifier.fillMaxSize().background(DarkBackground)) {
                    DiagnosticsScreen(
                        bluetoothDiagnostics = BluetoothDiagnostics(connectAttempts = 2, connectSuccesses = 2),
                        onSample = { sample },
                        onReset = {},
                        onBack = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/glidovo-screenshots/diagnostics.png")
    }

    @Test
    fun gesture_config_screen_renders() {
        composeTestRule.setContent {
            GlidovoTheme {
                Box(Modifier.fillMaxSize().background(DarkBackground)) {
                    GestureConfigScreen(settings = UserSettings(), onUpdate = {}, onBack = {})
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/glidovo-screenshots/gestures.png")
    }

    @Test
    fun shortcut_editor_screen_renders() {
        composeTestRule.setContent {
            GlidovoTheme {
                Box(Modifier.fillMaxSize().background(DarkBackground)) {
                    ShortcutEditorScreen(
                        hostOs = HostOs.WINDOWS,
                        customShortcuts = listOf(CustomShortcut("1", "DevTools", HidKeyCodes.MOD_LEFT_CTRL.toInt() or HidKeyCodes.MOD_LEFT_SHIFT.toInt(), HidKeyCodes.KEY_I)),
                        onTriggerAction = {},
                        onTriggerCustom = {},
                        onSaveCustom = {},
                        onDeleteCustom = {},
                        onBack = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/glidovo-screenshots/shortcuts.png")
    }

    @Test
    fun more_screen_renders() {
        composeTestRule.setContent {
            GlidovoTheme {
                Box(Modifier.fillMaxSize().background(DarkBackground)) {
                    MoreScreen(onNavigate = {})
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/glidovo-screenshots/more.png")
    }

    @Test
    fun about_glidovo_screen_renders() {
        composeTestRule.setContent {
            GlidovoTheme {
                Box(Modifier.fillMaxSize().background(DarkBackground)) {
                    AboutGlidovoScreen(onOpenPrivacyPolicy = {}, onOpenLegal = {}, onBack = {})
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/glidovo-screenshots/about_glidovo.png")
    }

    @Test
    fun legal_information_screen_renders() {
        composeTestRule.setContent {
            GlidovoTheme {
                Box(Modifier.fillMaxSize().background(DarkBackground)) {
                    LegalInformationScreen(onBack = {})
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/glidovo-screenshots/legal_information.png")
    }

    @Test
    fun privacy_policy_screen_renders() {
        composeTestRule.setContent {
            GlidovoTheme {
                Box(Modifier.fillMaxSize().background(DarkBackground)) {
                    PrivacyPolicyScreen(onBack = {})
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/glidovo-screenshots/privacy_policy.png")
    }

    @Test
    fun wifi_connection_screen_renders() {
        composeTestRule.setContent {
            GlidovoTheme {
                Box(Modifier.fillMaxSize().background(DarkBackground)) {
                    WifiConnectionScreen(
                        selectedMode = ConnectionMode.WIFI,
                        wifiState = WifiConnectionState.Disconnected,
                        wifiMetrics = TransportMetrics(activeTransport = ConnectionMode.WIFI),
                        discovered = listOf(
                            DiscoveredDesktop("srv-1", "LENOVO-WIN11", "192.168.1.42", 48720, "Windows", "1.1.0", "mouse,kb,udp", "mDNS")
                        ),
                        trustedHosts = emptyList(),
                        isScanning = false,
                        diagnosticMessage = null,
                        onSelectMode = {},
                        onRefresh = {},
                        onOpenBluetoothDevices = {},
                        onQrScanned = {},
                        onConnectPin = { _, _, _, _ -> },
                        onConnectTrusted = {},
                        onDisconnectWifi = {},
                        onRevokeTrusted = {},
                        onMessage = {},
                        onBack = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/glidovo-screenshots/wifi_connection.png")
    }

    @Test
    fun system_controls_screen_renders() {
        composeTestRule.setContent {
            GlidovoTheme {
                Box(Modifier.fillMaxSize().background(DarkBackground)) {
                    SystemControlsScreen(onAction = {}, onBack = {})
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/glidovo-screenshots/system_controls.png")
    }

    @Test
    fun update_available_dialog_renders() {
        val sampleRelease = ReleaseInfo(
            tagName = "v1.2.0",
            name = "Glidovo v1.2.0",
            notes = "• Added automatic in-app update popup with Download, Later, and Skip controls.\n• Improved Wi-Fi reconnect reliability after sleep.\n• Minor UI polish and performance improvements.",
            publishedAt = "2026-12-27",
            downloadUrl = "https://github.com/manjitgolconda/Glidovo/releases/latest/download/Glidovo.apk",
            htmlUrl = "https://github.com/manjitgolconda/Glidovo/releases/tag/v1.2.0",
            assetSizeBytes = 3_124_500L
        )
        composeTestRule.setContent {
            GlidovoTheme {
                Box(Modifier.fillMaxSize().background(DarkBackground)) {
                    UpdateAvailableDialog(
                        release = sampleRelease,
                        currentVersion = "1.1.1",
                        onDownload = {},
                        onLater = {},
                        onSkip = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/glidovo-screenshots/update_available_dialog.png")
    }
}
