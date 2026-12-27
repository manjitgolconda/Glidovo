package com.glidovo.remote.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.glidovo.remote.BuildConfig
import com.glidovo.remote.R
import com.glidovo.remote.core.settings.AppInfo
import com.glidovo.remote.ui.components.AppCard
import com.glidovo.remote.ui.components.IconBadge
import com.glidovo.remote.ui.components.SectionTitle
import com.glidovo.remote.ui.components.bounceClick
import com.glidovo.remote.ui.navigation.AppScreen
import com.glidovo.remote.ui.theme.AppTheme

@Composable
fun MoreScreen(
    onNavigate: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("more_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                SectionTitle("Control & Pairing")
                AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(8.dp)) {
                    MoreRow(Icons.Rounded.Wifi, "Wi-Fi & Hotspot", "Connect to Glidovo Desktop Receiver (GLV2)") { onNavigate(AppScreen.WIFI) }
                    MoreRow(Icons.Rounded.Bluetooth, "Bluetooth Devices", "Direct HID pairing & hosts") { onNavigate(AppScreen.DEVICES) }
                    MoreRow(Icons.Rounded.PowerSettingsNew, "System Controls", "Lock, Desktop, Task Manager, Power") { onNavigate(AppScreen.SYSTEM_CONTROLS) }
                    MoreRow(Icons.Rounded.Keyboard, "Full Landscape Keyboard", "Desktop 6-row layout with side pad") { onNavigate(AppScreen.KEYBOARD) }
                    MoreRow(Icons.Rounded.Terminal, "Custom Shortcuts", "System actions & user-defined combos") { onNavigate(AppScreen.SHORTCUTS) }
                    MoreRow(Icons.Rounded.Gesture, "Gestures & Tutorial", "Multi-touch tuning & reference") { onNavigate(AppScreen.GESTURES) }
                }
            }

            Column {
                SectionTitle("System & Diagnostics")
                AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(8.dp)) {
                    MoreRow(Icons.Rounded.Speed, "Live Diagnostics", "Measured app latency, queue & BT stats") { onNavigate(AppScreen.DIAGNOSTICS) }
                    MoreRow(Icons.Rounded.Settings, "Settings", "Profiles, pointer, theme & share") { onNavigate(AppScreen.SETTINGS) }
                    MoreRow(Icons.Rounded.Info, stringResource(R.string.title_about_glidovo), stringResource(R.string.subtitle_about_glidovo)) { onNavigate(AppScreen.ABOUT) }
                    MoreRow(Icons.Rounded.PrivacyTip, stringResource(R.string.about_privacy_policy), stringResource(R.string.about_privacy_policy_sub)) { onNavigate(AppScreen.PRIVACY_POLICY) }
                    MoreRow(Icons.AutoMirrored.Rounded.HelpOutline, "Help & Troubleshooting", "Windows pairing, disconnects & FAQ") { onNavigate(AppScreen.HELP) }
                }
            }

            AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Text("${AppInfo.APP_NAME} v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall, color = colors.text)
                Text("${AppInfo.TAGLINE} · ${AppInfo.ORGANISATION}", style = MaterialTheme.typography.labelMedium, color = colors.accent)
                Spacer(Modifier.height(6.dp))
                Text(
                    AppInfo.COPYRIGHT_NOTICE,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
            }
        }
    }
}

@Composable
private fun MoreRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .bounceClick(pressedScale = 0.98f, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, colors.accent, size = 40.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.text)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = colors.textMuted)
    }
}
