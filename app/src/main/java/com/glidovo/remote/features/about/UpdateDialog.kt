package com.glidovo.remote.features.about

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.glidovo.remote.core.update.ReleaseInfo
import com.glidovo.remote.ui.components.IconBadge
import com.glidovo.remote.ui.components.PrimaryButton
import com.glidovo.remote.ui.theme.AppTheme
import java.util.Locale

@Composable
fun UpdateAvailableDialog(
    release: ReleaseInfo,
    currentVersion: String,
    onDownload: () -> Unit,
    onLater: () -> Unit,
    onSkip: () -> Unit
) {
    val colors = AppTheme.colors
    val cleanCurrent = currentVersion.removePrefix("v").removePrefix("V")
    val metaParts = buildList {
        if (release.publishedAt.isNotBlank()) add(release.publishedAt)
        if (release.assetSizeBytes > 0L) {
            add(String.format(Locale.US, "%.2f MB", release.assetSizeBytes / (1024.0 * 1024.0)))
        }
    }

    Dialog(
        onDismissRequest = onLater,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(colors.accent.copy(alpha = 0.14f), colors.surface, colors.surface)
                    )
                )
                .border(1.dp, colors.outline, RoundedCornerShape(26.dp))
                .padding(22.dp)
                .testTag("update_available_dialog"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            IconBadge(Icons.Rounded.SystemUpdate, colors.accent, size = 48.dp)
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Update Available",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.text,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "v$cleanCurrent → ${release.tagName}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.accent,
                textAlign = TextAlign.Center
            )
            if (metaParts.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                    textAlign = TextAlign.Center
                )
            }

            if (release.notes.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.background.copy(alpha = 0.65f))
                        .border(1.dp, colors.outline, RoundedCornerShape(16.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp)
                ) {
                    Text(
                        text = release.notes.trim(),
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                        color = colors.textSecondary
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            PrimaryButton(
                text = "Download Update",
                icon = Icons.Rounded.Download,
                onClick = onDownload,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("update_dialog_download")
            )

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onSkip,
                    modifier = Modifier.testTag("update_dialog_skip")
                ) {
                    Text(
                        text = "Skip",
                        color = colors.textMuted,
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(Modifier.width(12.dp))
                TextButton(
                    onClick = onLater,
                    modifier = Modifier.testTag("update_dialog_later")
                ) {
                    Text(
                        text = "Later",
                        color = colors.textSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
