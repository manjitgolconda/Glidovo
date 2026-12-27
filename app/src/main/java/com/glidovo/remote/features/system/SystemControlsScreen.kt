package com.glidovo.remote.features.system

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.glidovo.remote.core.transport.GlidovoSystemAction
import com.glidovo.remote.ui.components.AppCard
import com.glidovo.remote.ui.components.IconBadge
import com.glidovo.remote.ui.components.ScreenHeader
import com.glidovo.remote.ui.components.SectionTitle
import com.glidovo.remote.ui.components.bounceClick
import com.glidovo.remote.ui.theme.AppTheme

@Composable
fun SystemControlsScreen(
    onAction: (GlidovoSystemAction) -> Unit,
    onBack: () -> Unit
) {
    val colors = AppTheme.colors
    var pendingConfirm by remember { mutableStateOf<GlidovoSystemAction?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("system_controls_screen")
    ) {
        ScreenHeader(title = "System Controls", subtitle = "Safe PC actions (no shell execution)", onBack = onBack)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionTitle("Quick Actions")
                AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(8.dp)) {
                    ActionRow(Icons.Rounded.Lock, GlidovoSystemAction.LOCK, "Lock your PC immediately", false) { onAction(GlidovoSystemAction.LOCK) }
                    ActionRow(Icons.Rounded.DesktopWindows, GlidovoSystemAction.SHOW_DESKTOP, "Toggle desktop view", false) { onAction(GlidovoSystemAction.SHOW_DESKTOP) }
                    ActionRow(Icons.Rounded.Apps, GlidovoSystemAction.SWITCH_APP, "Alt+Tab application switcher", false) { onAction(GlidovoSystemAction.SWITCH_APP) }
                    ActionRow(Icons.Rounded.Speed, GlidovoSystemAction.TASK_MANAGER, "Open Windows Task Manager", false) { onAction(GlidovoSystemAction.TASK_MANAGER) }
                    ActionRow(Icons.Rounded.Screenshot, GlidovoSystemAction.SCREENSHOT, "Launch Snipping Tool", false) { onAction(GlidovoSystemAction.SCREENSHOT) }
                }

                SectionTitle("Power (Wi-Fi / Hotspot Receiver)")
                AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(8.dp)) {
                    ActionRow(Icons.Rounded.Bedtime, GlidovoSystemAction.SLEEP, "Put PC to sleep (confirmation required)", true) { pendingConfirm = GlidovoSystemAction.SLEEP }
                    ActionRow(Icons.Rounded.RestartAlt, GlidovoSystemAction.RESTART, "Restart PC (confirmation required)", true) { pendingConfirm = GlidovoSystemAction.RESTART }
                    ActionRow(Icons.Rounded.PowerSettingsNew, GlidovoSystemAction.SHUTDOWN, "Shut down PC (confirmation required)", true) { pendingConfirm = GlidovoSystemAction.SHUTDOWN }
                }
            }
        }
    }

    pendingConfirm?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingConfirm = null },
            title = { Text("Confirm ${action.label}") },
            text = { Text("Are you sure you want to send '${action.label}' to your connected PC?") },
            confirmButton = {
                TextButton(onClick = {
                    pendingConfirm = null
                    onAction(action)
                }) {
                    Text(action.label, color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirm = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    action: GlidovoSystemAction,
    subtitle: String,
    destructive: Boolean,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .bounceClick(pressedScale = 0.98f, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, if (destructive) colors.danger else colors.accent, size = 40.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(action.label, style = MaterialTheme.typography.titleSmall, color = colors.text)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = colors.textMuted)
    }
}
