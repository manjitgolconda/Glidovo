package com.glidovo.remote.features.share

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.glidovo.remote.R
import com.glidovo.remote.core.settings.AppInfo
import com.glidovo.remote.core.share.GlidovoShareHelper
import com.glidovo.remote.core.share.ShareApkOutcome
import com.glidovo.remote.ui.components.AppCard
import com.glidovo.remote.ui.components.IconAction
import com.glidovo.remote.ui.components.IconBadge
import com.glidovo.remote.ui.components.PrimaryButton
import com.glidovo.remote.ui.components.SectionTitle
import com.glidovo.remote.ui.components.bounceClick
import com.glidovo.remote.ui.theme.AppTheme

@Composable
fun ShareGlidovoSection(
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showQrDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.testTag("share_glidovo_section")) {
        SectionTitle(stringResource(R.string.section_share_glidovo))
        AppCard(
            Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
        ) {
            ShareRow(
                icon = Icons.Rounded.Share,
                title = stringResource(R.string.share_with_friends),
                subtitle = stringResource(R.string.share_with_friends_sub),
                testTag = "share_friends_row"
            ) {
                if (!GlidovoShareHelper.shareWithFriends(context)) {
                    onMessage("No compatible sharing app found.")
                }
            }
            ShareRow(
                icon = Icons.Rounded.ContentCopy,
                title = stringResource(R.string.copy_download_link),
                subtitle = stringResource(R.string.copy_download_link_sub),
                testTag = "copy_link_row"
            ) {
                onMessage(GlidovoShareHelper.copyDownloadLink(context))
            }
            ShareRow(
                icon = Icons.Rounded.QrCode2,
                title = stringResource(R.string.share_via_qr),
                subtitle = stringResource(R.string.share_via_qr_sub),
                testTag = "share_qr_row"
            ) {
                showQrDialog = true
            }
            ShareRow(
                icon = Icons.Rounded.InstallMobile,
                title = stringResource(R.string.share_apk),
                subtitle = stringResource(R.string.share_apk_sub),
                testTag = "share_apk_row"
            ) {
                val outcome = GlidovoShareHelper.shareInstalledApk(context)
                if (outcome == ShareApkOutcome.FALLBACK_TO_LINK) {
                    onMessage("Direct APK unavailable for split install — shared download link instead.")
                }
            }
        }
    }

    if (showQrDialog) {
        QrCodeShareDialog(
            onDismiss = { showQrDialog = false },
            onMessage = onMessage
        )
    }
}

@Composable
private fun ShareRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .bounceClick(pressedScale = 0.98f, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, colors.accent, size = 38.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.text)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = colors.textMuted)
    }
}

@Composable
fun QrCodeShareDialog(
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = AppTheme.colors
    val qrBitmap = remember { GlidovoShareHelper.generateQrBitmap(AppInfo.DIRECT_APK_DOWNLOAD_URL, 512) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(colors.surface)
                .border(1.dp, colors.outline, RoundedCornerShape(28.dp))
                .padding(20.dp)
                .testTag("qr_share_dialog"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Scan to download ${AppInfo.APP_NAME}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.text
                    )
                    Text(
                        AppInfo.ORGANISATION,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.accent
                    )
                }
                IconAction(Icons.Rounded.Close, "Close QR dialog", onDismiss)
            }

            Spacer(Modifier.height(16.dp))

            Box(
                Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White)
                    .padding(14.dp)
            ) {
                Image(
                    bitmap = qrBitmap.asImageBitmap(),
                    contentDescription = "QR code for ${AppInfo.APP_NAME} APK download",
                    modifier = Modifier.size(210.dp)
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(
                AppInfo.DIRECT_APK_DOWNLOAD_URL,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(18.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PrimaryButton(
                    text = "Save QR",
                    icon = Icons.Rounded.Download,
                    tonal = true,
                    onClick = {
                        GlidovoShareHelper.saveQrCode(context, qrBitmap)
                            .onSuccess { onMessage(it) }
                            .onFailure { onMessage("Could not save QR code: ${it.message ?: "unknown error"}") }
                    },
                    modifier = Modifier.weight(1f)
                )
                PrimaryButton(
                    text = "Share QR",
                    icon = Icons.Rounded.Share,
                    onClick = {
                        if (!GlidovoShareHelper.shareQrCode(context, qrBitmap)) {
                            onMessage("Could not share QR code.")
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
