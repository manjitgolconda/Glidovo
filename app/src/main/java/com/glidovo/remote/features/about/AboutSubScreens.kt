package com.glidovo.remote.features.about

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glidovo.remote.BuildConfig
import com.glidovo.remote.R
import com.glidovo.remote.core.settings.AppInfo
import com.glidovo.remote.core.share.GlidovoShareHelper
import com.glidovo.remote.core.update.GlidovoUpdateChecker
import com.glidovo.remote.core.update.UpdateCheckResult
import com.glidovo.remote.features.settings.AppLogo
import com.glidovo.remote.ui.components.AppCard
import com.glidovo.remote.ui.components.IconBadge
import com.glidovo.remote.ui.components.PrimaryButton
import com.glidovo.remote.ui.components.ScreenHeader
import com.glidovo.remote.ui.components.SectionTitle
import com.glidovo.remote.ui.components.bounceClick
import com.glidovo.remote.ui.theme.AppTheme
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun AboutGlidovoScreen(
    onOpenPrivacyPolicy: () -> Unit,
    onOpenLegal: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val colors = AppTheme.colors
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<UpdateCheckResult?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("about_glidovo_screen")
    ) {
        ScreenHeader(
            title = stringResource(R.string.title_about_glidovo),
            subtitle = stringResource(R.string.subtitle_about_glidovo),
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
                // Hero product identity card
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(colors.accent.copy(alpha = 0.16f), colors.surface)
                            )
                        )
                        .border(1.dp, colors.outline, RoundedCornerShape(26.dp))
                        .padding(24.dp)
                        .testTag("about_card"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AppLogo(size = 80.dp)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        AppInfo.APP_NAME,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.text
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.app_tagline),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.accent,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.version_build_format, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.height(14.dp))
                    Column(
                        Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.accentFaint)
                            .border(1.dp, colors.accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            stringResource(R.string.developer_byline, AppInfo.DEVELOPER_NAME),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.text,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            AppInfo.ORGANISATION,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent
                        )
                    }
                }

                // Developer info card
                AppCard(
                    Modifier.fillMaxWidth().testTag("developer_card"),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.Person, colors.accent, size = 44.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(AppInfo.DEVELOPER_NAME, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.text)
                            Text("${AppInfo.DEVELOPER_ROLE} · ${AppInfo.ORGANISATIONAL_UNIT}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            Spacer(Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.LocationOn, null, tint = colors.textMuted, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(AppInfo.LOCATION, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                            }
                        }
                    }
                }

                // Inline update result card (only shown after user taps Check for Updates)
                updateResult?.let { result ->
                    UpdateStatusCard(
                        result = result,
                        onDownload = { url -> AppInfo.openExternalUri(context, url) }
                    )
                }

                // Actions card
                AppCard(
                    Modifier.fillMaxWidth().testTag("about_links"),
                    contentPadding = PaddingValues(8.dp)
                ) {
                    AboutActionRow(
                        icon = Icons.Rounded.SystemUpdate,
                        title = stringResource(R.string.about_check_updates),
                        subtitle = if (checking) "Checking GitHub Releases…" else stringResource(R.string.about_check_updates_sub),
                        trailing = {
                            if (checking) {
                                CircularProgressIndicator(
                                    color = colors.accent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = colors.textMuted)
                            }
                        }
                    ) {
                        if (!checking) {
                            checking = true
                            scope.launch {
                                updateResult = GlidovoUpdateChecker.checkForUpdates(BuildConfig.VERSION_NAME)
                                checking = false
                            }
                        }
                    }
                    AboutActionRow(
                        icon = Icons.Rounded.Share,
                        title = stringResource(R.string.section_share_glidovo),
                        subtitle = stringResource(R.string.share_with_friends_sub)
                    ) {
                        GlidovoShareHelper.shareWithFriends(context)
                    }
                    AboutActionRow(
                        icon = Icons.Rounded.Code,
                        title = stringResource(R.string.about_github_repo),
                        subtitle = stringResource(R.string.about_github_repo_sub),
                        external = true
                    ) {
                        AppInfo.openExternalUri(context, AppInfo.REPOSITORY_URL)
                    }
                    AboutActionRow(
                        icon = Icons.Rounded.BugReport,
                        title = stringResource(R.string.about_report_issue),
                        subtitle = stringResource(R.string.about_report_issue_sub),
                        external = true
                    ) {
                        AppInfo.openExternalUri(context, AppInfo.ISSUES_URL)
                    }
                    AboutActionRow(
                        icon = Icons.Rounded.PrivacyTip,
                        title = stringResource(R.string.about_privacy_policy),
                        subtitle = stringResource(R.string.about_privacy_policy_sub),
                        onClick = onOpenPrivacyPolicy
                    )
                    AboutActionRow(
                        icon = Icons.Rounded.Gavel,
                        title = stringResource(R.string.about_legal_info),
                        subtitle = stringResource(R.string.about_legal_info_sub),
                        onClick = onOpenLegal
                    )
                }

                Text(
                    AppInfo.COPYRIGHT_NOTICE,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun UpdateStatusCard(
    result: UpdateCheckResult,
    onDownload: (String) -> Unit
) {
    val colors = AppTheme.colors
    when (result) {
        is UpdateCheckResult.UpdateAvailable -> {
            val rel = result.release
            val sizeLabel = if (rel.assetSizeBytes > 0L) {
                String.format(Locale.US, " · %.2f MB", rel.assetSizeBytes / (1024.0 * 1024.0))
            } else ""
            AppCard(Modifier.fillMaxWidth(), borderColor = colors.accent.copy(alpha = 0.5f), contentPadding = PaddingValues(16.dp)) {
                Text("Update available: ${rel.tagName}$sizeLabel", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.accent)
                if (rel.publishedAt.isNotEmpty()) {
                    Text("Released ${rel.publishedAt}", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                }
                if (rel.notes.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(rel.notes.take(400), style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
                Spacer(Modifier.height(12.dp))
                PrimaryButton(
                    text = "Download Update",
                    icon = Icons.Rounded.Download,
                    onClick = { onDownload(rel.downloadUrl) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        is UpdateCheckResult.UpToDate -> {
            AppCard(Modifier.fillMaxWidth(), borderColor = colors.success.copy(alpha = 0.4f), contentPadding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = colors.success, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("You're up to date (${result.latestTag}).", style = MaterialTheme.typography.bodySmall, color = colors.text)
                }
            }
        }
        UpdateCheckResult.NoReleasePublished -> {
            AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Text("No stable release is published on GitHub yet.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
        }
        is UpdateCheckResult.RateLimited -> {
            AppCard(Modifier.fillMaxWidth(), borderColor = colors.warning.copy(alpha = 0.4f), contentPadding = PaddingValues(14.dp)) {
                Text(result.message, style = MaterialTheme.typography.bodySmall, color = colors.warning)
            }
        }
        is UpdateCheckResult.Error -> {
            AppCard(Modifier.fillMaxWidth(), borderColor = colors.danger.copy(alpha = 0.4f), contentPadding = PaddingValues(14.dp)) {
                Text(result.message, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
        }
    }
}

@Composable
private fun AboutActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    external: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .bounceClick(pressedScale = 0.98f, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, colors.accent, size = 38.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.text)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
        }
        if (trailing != null) {
            trailing()
        } else {
            Icon(
                if (external) Icons.AutoMirrored.Rounded.OpenInNew else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                null,
                tint = colors.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun LegalInformationScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val colors = AppTheme.colors
    val noticesText = remember(context) {
        try {
            context.assets.open(AppInfo.THIRD_PARTY_NOTICES_ASSET).bufferedReader().use { it.readText().trim() }
        } catch (_: Exception) {
            "${AppInfo.COPYRIGHT_NOTICE}\n${AppInfo.ORGANISATION}"
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("legal_screen")
    ) {
        ScreenHeader(
            title = stringResource(R.string.title_legal_info),
            subtitle = stringResource(R.string.subtitle_legal_info),
            onBack = onBack
        )
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column {
                    SectionTitle(AppInfo.APP_NAME)
                    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                        Text(AppInfo.APP_NAME, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.text)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${AppInfo.COPYRIGHT_NOTICE}\n${AppInfo.ORGANISATION} (${AppInfo.ORGANISATIONAL_UNIT})",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
                Column {
                    SectionTitle("Third-Party Notices & Licences")
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.outline, RoundedCornerShape(20.dp))
                            .padding(16.dp)
                    ) {
                        Text(
                            text = noticesText,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            ),
                            color = colors.textSecondary
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val colors = AppTheme.colors

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("privacy_policy_screen")
    ) {
        ScreenHeader(
            title = stringResource(R.string.title_privacy_policy),
            subtitle = stringResource(R.string.subtitle_privacy_policy),
            onBack = onBack
        )
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppCard(Modifier.fillMaxWidth(), borderColor = colors.accent.copy(alpha = 0.35f), contentPadding = PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.Security, colors.accent, size = 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Private by Design", style = MaterialTheme.typography.titleMedium, color = colors.text)
                            Text("No ads, no analytics, no accounts", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                    }
                }

                AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                    PrivacyItem("Local Bluetooth Input", "Mouse, keyboard, touchpad, air mouse, and media inputs travel directly over Bluetooth HID to your paired host device. They never pass through any server.")
                    PrivacyItem("Update Checks", "Glidovo queries the official GitHub Releases API (api.github.com/repos/${AppInfo.GITHUB_REPOSITORY}/releases/latest) at most once every 6 hours when opened, or when you tap Check for Updates inside About Glidovo. Zero personal data is sent, and offline failures are ignored silently.")
                    PrivacyItem("No Tracking or Ads", "There are no advertising SDKs, analytics SDKs, crash reporters, or telemetry services bundled in Glidovo.")
                    PrivacyItem("Local-Only Storage", "Preferences, saved snippets, custom shortcuts, and your last paired Bluetooth address remain strictly on your device.")
                    PrivacyItem("Backup Protection", "Cloud auto-backup is disabled (allowBackup=\"false\"). Sharing QR codes or APKs uses scoped MediaStore / FileProvider with no storage permissions.")
                }

                PrimaryButton(
                    text = stringResource(R.string.view_online_privacy_policy),
                    icon = Icons.Rounded.Lock,
                    tonal = true,
                    onClick = { AppInfo.openExternalUri(context, AppInfo.PRIVACY_POLICY_URL) },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(8.dp))
                Text(
                    AppInfo.COPYRIGHT_NOTICE,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun PrivacyItem(title: String, body: String) {
    val colors = AppTheme.colors
    Column(Modifier.padding(vertical = 6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = colors.text)
        Spacer(Modifier.height(2.dp))
        Text(body, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
    }
}
