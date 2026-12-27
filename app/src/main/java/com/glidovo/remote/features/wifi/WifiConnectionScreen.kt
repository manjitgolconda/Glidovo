package com.glidovo.remote.features.wifi

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.glidovo.remote.core.settings.AppInfo
import com.glidovo.remote.core.transport.ConnectionMode
import com.glidovo.remote.core.transport.TransportMetrics
import com.glidovo.remote.core.wifi.DiscoveredDesktop
import com.glidovo.remote.core.wifi.Glv2Codec
import com.glidovo.remote.core.wifi.TrustedWifiHost
import com.glidovo.remote.core.wifi.WifiConnectionState
import com.glidovo.remote.ui.components.AppCard
import com.glidovo.remote.ui.components.IconAction
import com.glidovo.remote.ui.components.IconBadge
import com.glidovo.remote.ui.components.PrimaryButton
import com.glidovo.remote.ui.components.ScreenHeader
import com.glidovo.remote.ui.components.SectionTitle
import com.glidovo.remote.ui.components.TagLabel
import com.glidovo.remote.ui.components.bounceClick
import com.glidovo.remote.ui.theme.AppTheme
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import java.util.Locale

@Composable
fun WifiConnectionScreen(
    selectedMode: ConnectionMode,
    wifiState: WifiConnectionState,
    wifiMetrics: TransportMetrics,
    discovered: List<DiscoveredDesktop>,
    trustedHosts: List<TrustedWifiHost>,
    isScanning: Boolean,
    diagnosticMessage: String?,
    onSelectMode: (ConnectionMode) -> Unit,
    onRefresh: () -> Unit,
    onOpenBluetoothDevices: () -> Unit,
    onQrScanned: (String) -> Unit,
    onConnectPin: (host: String, port: Int, pin: String, label: String) -> Unit,
    onConnectTrusted: (TrustedWifiHost) -> Unit,
    onDisconnectWifi: () -> Unit,
    onRevokeTrusted: (String) -> Unit,
    onMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val colors = AppTheme.colors
    var showManualDialog by remember { mutableStateOf(false) }
    var pinTarget by remember { mutableStateOf<DiscoveredDesktop?>(null) }

    val qrLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        if (!contents.isNullOrBlank()) {
            onQrScanned(contents)
        }
    }

    val camPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            qrLauncher.launch(
                ScanOptions().apply {
                    setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                    setPrompt("Point at the QR code on Glidovo Desktop Receiver")
                    setBeepEnabled(false)
                    setOrientationLocked(false)
                }
            )
        } else {
            onMessage("Camera permission denied — use Manual IP + PIN pairing instead.")
        }
    }

    fun launchQrScanner() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            qrLauncher.launch(
                ScanOptions().apply {
                    setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                    setPrompt("Point at the QR code on Glidovo Desktop Receiver")
                    setBeepEnabled(false)
                    setOrientationLocked(false)
                }
            )
        } else {
            camPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("wifi_connection_screen")
    ) {
        ScreenHeader(
            title = "Connections",
            subtitle = "Bluetooth, Wi-Fi & Hotspot",
            onBack = onBack
        ) {
            if (selectedMode != ConnectionMode.BLUETOOTH) {
                IconAction(Icons.Rounded.Refresh, "Refresh devices", onRefresh)
            }
        }

        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 3 Connection Mode Cards
                item("modes") {
                    SectionTitle("Connection Mode")
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModeCard(
                            icon = Icons.Rounded.Bluetooth,
                            title = "Bluetooth",
                            subtitle = "Direct HID connectivity — no desktop app required",
                            selected = selectedMode == ConnectionMode.BLUETOOTH,
                            onClick = {
                                onSelectMode(ConnectionMode.BLUETOOTH)
                                onOpenBluetoothDevices()
                            }
                        )
                        ModeCard(
                            icon = Icons.Rounded.Wifi,
                            title = "Wi-Fi",
                            subtitle = "High-performance local-network control (GLV2 encrypted)",
                            selected = selectedMode == ConnectionMode.WIFI,
                            onClick = { onSelectMode(ConnectionMode.WIFI) }
                        )
                        ModeCard(
                            icon = Icons.Rounded.WifiTethering,
                            title = "Hotspot",
                            subtitle = "Direct phone-to-PC control without an external router",
                            selected = selectedMode == ConnectionMode.HOTSPOT,
                            onClick = { onSelectMode(ConnectionMode.HOTSPOT) }
                        )
                    }
                }

                // Connected Device Dashboard (only real measured stats!)
                if (wifiState is WifiConnectionState.Connected || wifiState is WifiConnectionState.Connecting) {
                    item("dashboard") {
                        ConnectedDashboardCard(wifiState, wifiMetrics, onDisconnectWifi)
                    }
                }

                // Pair / Connect Actions
                item("pair_actions") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PrimaryButton(
                            text = "Scan QR Code",
                            icon = Icons.Rounded.QrCodeScanner,
                            onClick = { launchQrScanner() },
                            modifier = Modifier.weight(1f)
                        )
                        PrimaryButton(
                            text = "Enter IP",
                            icon = Icons.Rounded.Computer,
                            tonal = true,
                            onClick = { showManualDialog = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Hotspot setup tip when Hotspot selected
                if (selectedMode == ConnectionMode.HOTSPOT) {
                    item("hotspot_tip") {
                        AppCard(Modifier.fillMaxWidth(), borderColor = colors.accent.copy(alpha = 0.3f), contentPadding = PaddingValues(14.dp)) {
                            Text("Hotspot Setup", style = MaterialTheme.typography.titleSmall, color = colors.text)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Connect your PC to this phone's hotspot (or vice versa), start Glidovo Desktop Receiver, then tap Refresh, Scan QR Code, or Enter IP shown in the receiver dashboard.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }

                // Discovered Desktop Receivers
                item("discovered_header") {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionTitle("Discovered Desktops", Modifier.weight(1f))
                        if (isScanning) {
                            CircularProgressIndicator(color = colors.accent, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                if (discovered.isEmpty()) {
                    item("no_devices") {
                        AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                            Text(
                                if (isScanning) "Scanning local network for Glidovo Desktop Receiver…"
                                else diagnosticMessage ?: "No desktops found. Make sure Glidovo Desktop Receiver is running.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                } else {
                    items(discovered, key = { it.serverId }) { dev ->
                        val trusted = trustedHosts.firstOrNull { it.serverId == dev.serverId }
                        AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconBadge(Icons.Rounded.Computer, colors.accent, size = 40.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(dev.name, style = MaterialTheme.typography.titleSmall, color = colors.text)
                                        if (trusted != null) {
                                            Spacer(Modifier.width(6.dp))
                                            TagLabel("TRUSTED", colors.success)
                                        }
                                    }
                                    Text("${dev.os} · ${dev.host}:${dev.port} (${dev.source})", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                                }
                                TextButton(onClick = {
                                    if (trusted != null) onConnectTrusted(trusted.copy(host = dev.host, port = dev.port))
                                    else pinTarget = dev
                                }) {
                                    Text(if (trusted != null) "Connect" else "Pair", color = colors.accent, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Saved Trusted Computers
                if (trustedHosts.isNotEmpty()) {
                    item("trusted_header") {
                        SectionTitle("Trusted Computers", Modifier.padding(top = 4.dp))
                    }
                    items(trustedHosts, key = { "trusted_${it.serverId}" }) { host ->
                        AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconBadge(Icons.Rounded.VerifiedUser, colors.success, size = 38.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(host.name, style = MaterialTheme.typography.titleSmall, color = colors.text)
                                    Text("${host.os} · ${host.host}:${host.port}", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                                }
                                IconAction(Icons.Rounded.DeleteOutline, "Revoke", { onRevokeTrusted(host.serverId) })
                                Spacer(Modifier.width(4.dp))
                                TextButton(onClick = { onConnectTrusted(host) }) {
                                    Text("Connect", color = colors.accent, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Desktop Receiver Download Section
                item("receiver_download") {
                    SectionTitle("Glidovo Desktop Receiver", Modifier.padding(top = 6.dp))
                    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                        Text(
                            "Install the lightweight Windows companion app for encrypted Wi-Fi & Hotspot control, Unicode typing, and system actions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                        Spacer(Modifier.height(12.dp))
                        PrimaryButton(
                            text = "Download for Windows",
                            icon = Icons.Rounded.Download,
                            onClick = { AppInfo.openExternalUri(context, AppInfo.DESKTOP_RECEIVER_DOWNLOAD_URL) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryButton(
                                text = "Copy URL",
                                icon = Icons.Rounded.ContentCopy,
                                tonal = true,
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("Glidovo Desktop Receiver", AppInfo.DESKTOP_RECEIVER_DOWNLOAD_URL))
                                    onMessage("Desktop Receiver link copied!")
                                },
                                modifier = Modifier.weight(1f)
                            )
                            PrimaryButton(
                                text = "Share Link",
                                icon = Icons.Rounded.Share,
                                tonal = true,
                                onClick = {
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "Download Glidovo Desktop Receiver for Windows:\n${AppInfo.DESKTOP_RECEIVER_DOWNLOAD_URL}")
                                    }
                                    try { context.startActivity(Intent.createChooser(intent, "Share Desktop Receiver")) } catch (_: Exception) {}
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                item("pad") { Spacer(Modifier.height(20.dp)) }
            }
        }
    }

    if (showManualDialog) {
        ManualIpPinDialog(
            initialHost = "",
            initialPort = Glv2Codec.DEFAULT_PORT,
            title = "Connect Manually",
            onDismiss = { showManualDialog = false },
            onSubmit = { host, port, pin ->
                showManualDialog = false
                onConnectPin(host, port, pin, host)
            }
        )
    }

    pinTarget?.let { target ->
        ManualIpPinDialog(
            initialHost = target.host,
            initialPort = target.port,
            title = "Pair with ${target.name}",
            onDismiss = { pinTarget = null },
            onSubmit = { host, port, pin ->
                pinTarget = null
                onConnectPin(host, port, pin, target.name)
            }
        )
    }
}

@Composable
private fun ModeCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) colors.accentFaint else colors.surface)
            .border(1.dp, if (selected) colors.accent else colors.outline, RoundedCornerShape(20.dp))
            .bounceClick(pressedScale = 0.98f, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, if (selected) colors.accent else colors.textSecondary, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.text)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
        }
        if (selected) TagLabel("ACTIVE", colors.accent)
    }
}

@Composable
private fun ConnectedDashboardCard(
    state: WifiConnectionState,
    metrics: TransportMetrics,
    onDisconnect: () -> Unit
) {
    val colors = AppTheme.colors
    val connected = state as? WifiConnectionState.Connected
    AppCard(
        Modifier.fillMaxWidth().testTag("connected_dashboard_card"),
        borderColor = (if (connected != null) colors.success else colors.warning).copy(alpha = 0.45f),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                if (connected?.mode == ConnectionMode.HOTSPOT) Icons.Rounded.WifiTethering else Icons.Rounded.Wifi,
                if (connected != null) colors.success else colors.warning,
                size = 42.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    connected?.serverName ?: (state as WifiConnectionState.Connecting).label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.text
                )
                Text(
                    if (connected != null) "${connected.mode.label} · ${connected.host}:${connected.port}"
                    else "Establishing encrypted GLV2 session…",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            if (connected != null) TagLabel(metrics.quality.label.uppercase(), colors.success)
        }

        if (connected != null) {
            Spacer(Modifier.height(12.dp))
            val rttText = metrics.rttMsMedian?.let { String.format(Locale.US, "%.1f ms", it) } ?: "—"
            val p95Text = metrics.rttMsP95?.let { String.format(Locale.US, "%.1f ms", it) } ?: "—"
            val lossText = metrics.packetLossPercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: "—"
            val pathText = if (metrics.udpActive) "UDP+TCP" else "TCP"
            Text(
                "RTT median: $rttText · P95: $p95Text · Loss: $lossText · Path: $pathText",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                text = "Disconnect",
                icon = Icons.Rounded.LinkOff,
                tonal = true,
                onClick = onDisconnect,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ManualIpPinDialog(
    initialHost: String,
    initialPort: Int,
    title: String,
    onDismiss: () -> Unit,
    onSubmit: (host: String, port: Int, pin: String) -> Unit
) {
    var host by remember { mutableStateOf(initialHost) }
    var portText by remember { mutableStateOf(initialPort.toString()) }
    var pin by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it.trim() },
                    label = { Text("PC IP Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = portText,
                    onValueChange = { portText = it.filter(Char::isDigit).take(5) },
                    label = { Text("Port") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter(Char::isDigit).take(6) },
                    label = { Text("6-Digit Pairing PIN") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = host.isNotBlank() && pin.length == 6,
                onClick = {
                    val port = portText.toIntOrNull()?.takeIf { it in 1..65535 } ?: Glv2Codec.DEFAULT_PORT
                    onSubmit(host, port, pin)
                }
            ) {
                Text("Pair")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
