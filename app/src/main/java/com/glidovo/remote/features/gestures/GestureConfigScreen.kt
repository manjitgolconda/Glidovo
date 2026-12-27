package com.glidovo.remote.features.gestures

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.glidovo.remote.core.settings.ShortcutAction
import com.glidovo.remote.core.settings.UserSettings
import com.glidovo.remote.ui.components.AppCard
import com.glidovo.remote.ui.components.ScreenHeader
import com.glidovo.remote.ui.components.SectionTitle
import com.glidovo.remote.ui.components.SegmentedControl
import com.glidovo.remote.ui.components.SettingSliderRow
import com.glidovo.remote.ui.components.SettingSwitchRow
import com.glidovo.remote.ui.components.TagLabel
import com.glidovo.remote.ui.theme.AppTheme

private val FOUR_FINGER_OPTIONS = listOf(
    ShortcutAction.SHOW_DESKTOP,
    ShortcutAction.TASK_VIEW,
    ShortcutAction.MINIMIZE_ALL,
    ShortcutAction.SCREENSHOT
)

@Composable
fun GestureConfigScreen(
    settings: UserSettings,
    onUpdate: ((UserSettings) -> UserSettings) -> Unit,
    onBack: () -> Unit
) {
    val colors = AppTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("gesture_config_screen")
    ) {
        ScreenHeader(
            title = "Gestures",
            subtitle = "Sensitivity, timing & tutorial",
            onBack = onBack
        )
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column {
                    SectionTitle("Controls")
                    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                        SettingSwitchRow(
                            Icons.Rounded.TouchApp, "Tap to click", "1 finger = left, 2 = right, 3 = middle",
                            settings.tapToClick, { v -> onUpdate { it.copy(tapToClick = v) } }
                        )
                        SettingSwitchRow(
                            Icons.Rounded.Gesture, "Tap and drag", "Double-tap and hold to drag items",
                            settings.tapToDrag && settings.tapToClick, { v -> onUpdate { it.copy(tapToDrag = v) } },
                            enabled = settings.tapToClick
                        )
                        var dblMs by remember(settings.doubleTapWindowMs) { mutableFloatStateOf(settings.doubleTapWindowMs.toFloat()) }
                        SettingSliderRow(
                            icon = Icons.Rounded.Timer,
                            title = "Double-tap window",
                            valueLabel = if (dblMs.toLong() == 0L) "Instant" else "${dblMs.toLong()} ms",
                            value = dblMs,
                            valueRange = 0f..300f,
                            steps = 14,
                            onValueChange = { dblMs = it },
                            onValueChangeFinished = { onUpdate { it.copy(doubleTapWindowMs = dblMs.toLong()) } }
                        )
                        SettingSwitchRow(
                            Icons.Rounded.TouchApp, "Long-press right click", "Hold 1 finger still for right click",
                            settings.longPressRightClick, { v -> onUpdate { it.copy(longPressRightClick = v) } }
                        )
                        var lpMs by remember(settings.longPressMs) { mutableFloatStateOf(settings.longPressMs.toFloat()) }
                        SettingSliderRow(
                            icon = Icons.Rounded.Timer,
                            title = "Long-press duration",
                            valueLabel = "${lpMs.toLong()} ms",
                            value = lpMs,
                            valueRange = 250f..900f,
                            steps = 12,
                            onValueChange = { lpMs = it },
                            onValueChangeFinished = { onUpdate { it.copy(longPressMs = lpMs.toLong()) } }
                        )
                        SettingSwitchRow(
                            Icons.Rounded.ZoomIn, "Pinch to zoom", "2-finger spread/pinch sends host zoom shortcut",
                            settings.pinchToZoom, { v -> onUpdate { it.copy(pinchToZoom = v) } }
                        )
                        SettingSwitchRow(
                            Icons.Rounded.PanTool, "Palm rejection", "Ignores flagged palm contacts in gesture engine",
                            settings.palmRejection, { v -> onUpdate { it.copy(palmRejection = v) } }
                        )
                    }
                }

                Column {
                    SectionTitle("Four-Finger Tap Action")
                    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                        val sel = FOUR_FINGER_OPTIONS.indexOf(settings.fourFingerTapAction).coerceAtLeast(0)
                        SegmentedControl(
                            options = listOf("Desktop", "Task View", "Min All", "Shot"),
                            selectedIndex = sel,
                            onSelect = { idx -> onUpdate { it.copy(fourFingerTapAction = FOUR_FINGER_OPTIONS[idx]) } }
                        )
                    }
                }

                Column {
                    SectionTitle("Gesture Tutorial")
                    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        TutorialRow("1 finger move", "Move cursor", "HID MOUSE", true)
                        TutorialRow("1 finger tap / double-tap", "Left / Double click", "HID MOUSE", true)
                        TutorialRow("Tap + slide", "Drag selection or window", "HID MOUSE", true)
                        TutorialRow("2 finger tap", "Right click", "HID MOUSE", true)
                        TutorialRow("2 finger drag", "Scroll vertical / horizontal", "HID MOUSE", true)
                        TutorialRow("2 finger pinch", "Zoom in / out", "SHORTCUT", false)
                        TutorialRow("3 finger tap", "Middle click", "HID MOUSE", true)
                        TutorialRow("3 finger swipe ↑ / ↓", "Task view / Show desktop", "SHORTCUT", false)
                        TutorialRow("3 finger swipe ← / →", "Switch virtual desktop", "SHORTCUT", false)
                        TutorialRow("4 finger swipe ↓", "Minimize all windows", "SHORTCUT", false)
                        TutorialRow("4 finger tap", "Configured action above", "SHORTCUT", false)
                    }
                }

                Text(
                    "Note: Native HID mouse reports work identically on any OS. Keyboard-shortcut gestures depend on your selected Host OS in Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun TutorialRow(gesture: String, action: String, badge: String, isNative: Boolean) {
    val colors = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(gesture, style = MaterialTheme.typography.titleSmall, color = colors.text)
            Text(action, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
        }
        Spacer(Modifier.width(8.dp))
        TagLabel(badge, if (isNative) colors.success else colors.warning)
    }
}
