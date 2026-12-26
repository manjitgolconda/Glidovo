package com.manjit.airlink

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
import com.manjit.airlink.core.bluetooth.HidConnectionState
import com.manjit.airlink.core.settings.HostOs
import com.manjit.airlink.core.settings.UserSettings
import com.manjit.airlink.features.devices.ConnectionStatusBar
import com.manjit.airlink.features.keyboard.FullKeyboardScreen
import com.manjit.airlink.features.keyboard.RemoteKeyboardSheet
import com.manjit.airlink.features.media.MediaRemoteScreen
import com.manjit.airlink.features.settings.SettingsScreen
import com.manjit.airlink.features.touchpad.MouseButtonsBar
import com.manjit.airlink.features.touchpad.TouchpadView
import com.manjit.airlink.ui.components.WelcomeScreen
import com.manjit.airlink.ui.theme.AirLinkTheme
import com.manjit.airlink.ui.theme.DarkBackground
import com.manjit.airlink.viewmodel.ModifierState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class AirLinkUiScreenshotTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun welcome_screen_renders() {
        composeTestRule.setContent {
            AirLinkTheme {
                Box(Modifier.fillMaxSize().background(DarkBackground)) {
                    WelcomeScreen(onGetStarted = {})
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/airlink-screenshots/welcome.png")
    }

    @Test
    fun touchpad_screen_renders() {
        composeTestRule.setContent {
            AirLinkTheme {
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
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/airlink-screenshots/touchpad.png")
    }

    @Test
    fun keyboard_sheet_windows_renders() {
        composeTestRule.setContent {
            AirLinkTheme {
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
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/airlink-screenshots/keyboard_sheet.png")
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land")
    fun full_keyboard_landscape_renders() {
        composeTestRule.setContent {
            AirLinkTheme {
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
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/airlink-screenshots/full_keyboard_land.png")
    }

    @Test
    fun media_remote_renders() {
        composeTestRule.setContent {
            AirLinkTheme {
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
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/airlink-screenshots/media_remote.png")
    }

    @Test
    fun settings_screen_renders() {
        composeTestRule.setContent {
            AirLinkTheme {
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
        composeTestRule.onRoot().captureRoboImage(filePath = "build/outputs/airlink-screenshots/settings.png")
    }
}
