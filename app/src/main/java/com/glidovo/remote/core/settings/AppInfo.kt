package com.glidovo.remote.core.settings

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Single authoritative configuration source for Glidovo identity, developer metadata,
 * Bluetooth HID labels, verified GitHub distribution URLs, and bundled legal notices.
 */
object AppInfo {
    // ── Official Application Identity ─────────────────────────────
    const val APP_NAME = "Glidovo"
    const val TAGLINE = "Wireless control. Effortless connectivity."
    const val CATEGORY = "Productivity and Utilities"
    const val APP_TYPE = "Wireless Mouse, Keyboard and Remote Control"

    // ── Developer & Organisation Identity ─────────────────────────
    const val DEVELOPER_NAME = "Manjit Golconda"
    const val ORGANISATION = "ManjitGolconda Labs"
    const val DEVELOPER_ROLE = "Developer & Maintainer"
    const val ORGANISATIONAL_UNIT = "Software Engineering"
    const val LOCATION = "Hyderabad, Telangana, India"
    const val COPYRIGHT_NOTICE = "© 2026 Manjit Golconda — original modifications and additions"

    // ── Bluetooth HID Device SDP Identity ─────────────────────────
    const val HID_NAME = "Glidovo"
    const val HID_DESCRIPTION = "Glidovo Wireless Mouse and Keyboard"
    const val HID_PROVIDER = "ManjitGolconda Labs"

    // ── Official Verified GitHub Distribution ─────────────────────
    const val GITHUB_USERNAME = "manjitgolconda"
    const val GITHUB_REPOSITORY = "manjitgolconda/Glidovo"
    const val APK_ASSET_NAME = "Glidovo.apk"
    const val DESKTOP_RECEIVER_ASSET_NAME = "Glidovo-Receiver-Windows-x64.exe"
    const val REPOSITORY_URL = "https://github.com/$GITHUB_REPOSITORY"
    const val RELEASES_URL = "$REPOSITORY_URL/releases"
    const val LATEST_RELEASE_API_URL = "https://api.github.com/repos/$GITHUB_REPOSITORY/releases/latest"
    const val DIRECT_APK_DOWNLOAD_URL = "$REPOSITORY_URL/releases/latest/download/$APK_ASSET_NAME"
    const val DESKTOP_RECEIVER_DOWNLOAD_URL = "$REPOSITORY_URL/releases/latest/download/$DESKTOP_RECEIVER_ASSET_NAME"
    const val ISSUES_URL = "$REPOSITORY_URL/issues"
    const val PRIVACY_POLICY_URL = "$REPOSITORY_URL/blob/main/PRIVACY.md"

    // ── Bundled Legal Notices Asset ───────────────────────────────
    const val THIRD_PARTY_NOTICES_ASSET = "licenses/THIRD_PARTY_NOTICES.txt"

    /** Exact default share message using the verified official APK download URL. */
    fun buildShareText(): String =
        "Turn your smartphone into a wireless mouse, keyboard and remote controller with $APP_NAME.\n\n" +
            "Download $APP_NAME for free:\n" +
            "$DIRECT_APK_DOWNLOAD_URL\n\n" +
            "Developed by $ORGANISATION."

    /**
     * Safely launches an external URI (`https://`, `http://`, or `mailto:`).
     * Returns `false` without throwing when [uriString] is null, blank, invalid, or unhandled.
     */
    fun openExternalUri(context: Context, uriString: String?): Boolean {
        val target = uriString?.trim().orEmpty()
        if (target.isEmpty()) return false
        val allowed = target.startsWith("https://") || target.startsWith("http://") || target.startsWith("mailto:")
        if (!allowed) return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
