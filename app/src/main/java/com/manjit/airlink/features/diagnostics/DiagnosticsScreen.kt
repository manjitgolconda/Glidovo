package com.manjit.airlink.features.diagnostics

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
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.manjit.airlink.core.bluetooth.BluetoothDiagnostics
import com.manjit.airlink.core.performance.LatencyStats
import com.manjit.airlink.core.performance.PerformanceSnapshot
import com.manjit.airlink.ui.components.AppCard
import com.manjit.airlink.ui.components.IconAction
import com.manjit.airlink.ui.components.IconBadge
import com.manjit.airlink.ui.components.ScreenHeader
import com.manjit.airlink.ui.components.SectionTitle
import com.manjit.airlink.ui.theme.AppTheme
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun DiagnosticsScreen(
    bluetoothDiagnostics: BluetoothDiagnostics,
    onSample: () -> PerformanceSnapshot,
    onReset: () -> Unit,
    onBack: () -> Unit
) {
    val colors = AppTheme.colors
    var snapshot by remember { mutableStateOf(onSample()) }

    LaunchedEffect(Unit) {
        while (true) {
            snapshot = onSample()
            delay(500L)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("diagnostics_screen")
    ) {
        ScreenHeader(
            title = "Diagnostics",
            subtitle = "Measured local app metrics",
            onBack = onBack
        ) {
            IconAction(Icons.Rounded.Refresh, "Reset counters", {
                onReset()
                snapshot = onSample()
            })
        }

        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppCard(Modifier.fillMaxWidth(), borderColor = colors.accent.copy(alpha = 0.35f)) {
                    Row(verticalAlignment = Alignment.Top) {
                        IconBadge(Icons.Rounded.Info, colors.accent, size = 36.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "App-side measurements only (monotonic System.nanoTime()). " +
                                "BT API submit time measures Android's sendReport() call — it does NOT " +
                                "measure over-the-air Bluetooth transit or Windows cursor arrival.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }

                Column {
                    SectionTitle("Pipeline Latency (P50 / P95 / P99)")
                    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        LatencyRow("Touch + Acceleration", snapshot.touchProcessing, asMs = false)
                        LatencyRow("Gesture Recognition", snapshot.gestureRecognition, asMs = false)
                        LatencyRow("HID Report Encode", snapshot.reportGeneration, asMs = false)
                        LatencyRow("Android BT API Submit", snapshot.reportSubmission, asMs = false)
                        LatencyRow("Mouse Report Interval", snapshot.reportInterval, asMs = true)
                    }
                }

                Column {
                    SectionTitle("Throughput & Queue")
                    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        MetricLine("Input rate", String.format(Locale.US, "%.1f ev/s", snapshot.inputEventsPerSec))
                        MetricLine("Report submit rate", String.format(Locale.US, "%.1f rpt/s", snapshot.reportsPerSec))
                        MetricLine("Total input events", snapshot.inputEventsTotal.toString())
                        MetricLine("Reports sent", snapshot.reportsSentTotal.toString())
                        MetricLine("Motion coalesced", snapshot.coalescedMotionTotal.toString())
                        MetricLine("Retries / Failed", "${snapshot.reportsRetriedTotal} / ${snapshot.reportsFailedTotal}")
                        MetricLine("Queue depth (cur / max)", "${snapshot.currentQueueDepth} / ${snapshot.maxQueueDepth}")
                    }
                }

                Column {
                    SectionTitle("Bluetooth Diagnostics")
                    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        MetricLine("Connect attempts", bluetoothDiagnostics.connectAttempts.toString())
                        MetricLine("Connect successes", bluetoothDiagnostics.connectSuccesses.toString())
                        MetricLine("Connect failures", bluetoothDiagnostics.connectFailures.toString())
                        MetricLine("Reconnect attempts", bluetoothDiagnostics.reconnectAttempts.toString())
                        MetricLine("Unexpected disconnects", bluetoothDiagnostics.unexpectedDisconnects.toString())
                        MetricLine("Last reason", bluetoothDiagnostics.lastDisconnectReason ?: "None")
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun LatencyRow(label: String, stats: LatencyStats, asMs: Boolean) {
    val colors = AppTheme.colors
    val valueText = if (stats.count == 0) {
        "No samples yet"
    } else if (asMs) {
        String.format(Locale.US, "%.2f / %.2f / %.2f ms", stats.p50Us / 1000.0, stats.p95Us / 1000.0, stats.p99Us / 1000.0)
    } else {
        String.format(Locale.US, "%.1f / %.1f / %.1f µs", stats.p50Us, stats.p95Us, stats.p99Us)
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        Text(
            valueText,
            style = MaterialTheme.typography.labelMedium,
            fontFamily = FontFamily.Monospace,
            color = if (stats.count == 0) colors.textMuted else colors.text
        )
    }
}

@Composable
private fun MetricLine(label: String, value: String) {
    val colors = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        Text(
            value,
            style = MaterialTheme.typography.labelMedium,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            color = colors.text
        )
    }
}
