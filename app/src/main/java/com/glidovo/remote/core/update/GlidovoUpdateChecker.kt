package com.glidovo.remote.core.update

import com.glidovo.remote.core.settings.AppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val tagName: String,
    val name: String,
    val notes: String,
    val publishedAt: String,
    val downloadUrl: String,
    val htmlUrl: String,
    val assetSizeBytes: Long,
    val desktopDownloadUrl: String? = null
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: ReleaseInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String, val latestTag: String) : UpdateCheckResult
    data object NoReleasePublished : UpdateCheckResult
    data class RateLimited(val message: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

/**
 * Lightweight GitHub Releases update checker for the official Glidovo repository.
 *
 * - Runs on manual check in About Glidovo and at most once every 6 hours when the app is foregrounded.
 * - Uses ETag caching (`If-None-Match`) to respect GitHub API rate limits.
 * - Never installs updates silently; the user decides whether to open the download URL.
 */
object GlidovoUpdateChecker {
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 8_000

    @Volatile private var cachedETag: String? = null
    @Volatile private var cachedResult: ReleaseInfo? = null

    /**
     * Compares two semantic version strings (e.g. `"1.0.0-debug"` vs `"v1.0.1"`).
     * Returns `< 0` if [current] is older than [latest], `0` if equal, `> 0` if newer.
     */
    fun compareSemVer(current: String, latest: String): Int {
        val a = parseVersionParts(current)
        val b = parseVersionParts(latest)
        val len = maxOf(a.size, b.size)
        for (i in 0 until len) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }

    private fun parseVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        return cleaned.split('.').mapNotNull { it.trim().toIntOrNull() }.ifEmpty { listOf(0) }
    }

    /** Parses a GitHub Releases API `/releases/latest` JSON payload. */
    fun parseReleaseJson(jsonText: String, currentVersion: String): UpdateCheckResult {
        return try {
            val root = JSONObject(jsonText)
            if (root.optBoolean("draft", false) || root.optBoolean("prerelease", false)) {
                return UpdateCheckResult.NoReleasePublished
            }
            val tagName = root.optString("tag_name").trim()
            if (tagName.isEmpty()) return UpdateCheckResult.NoReleasePublished

            val title = root.optString("name").trim().ifEmpty { "Glidovo $tagName" }
            val body = root.optString("body").trim()
            val publishedAt = root.optString("published_at").trim().take(10)
            val htmlUrl = root.optString("html_url").trim().ifEmpty { AppInfo.RELEASES_URL }

            var downloadUrl = AppInfo.DIRECT_APK_DOWNLOAD_URL
            var desktopUrl: String? = null
            var sizeBytes = 0L
            val assets = root.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    val url = asset.optString("browser_download_url").trim()
                    if (url.startsWith("https://")) {
                        if (name.equals(AppInfo.APK_ASSET_NAME, ignoreCase = true) || name.endsWith(".apk", ignoreCase = true)) {
                            downloadUrl = url
                            sizeBytes = asset.optLong("size", 0L)
                        } else if (name.equals(AppInfo.DESKTOP_RECEIVER_ASSET_NAME, ignoreCase = true)) {
                            desktopUrl = url
                        }
                    }
                }
            }

            val info = ReleaseInfo(
                tagName = tagName,
                name = title,
                notes = body,
                publishedAt = publishedAt,
                downloadUrl = downloadUrl,
                htmlUrl = htmlUrl,
                assetSizeBytes = sizeBytes,
                desktopDownloadUrl = desktopUrl
            )
            cachedResult = info

            if (compareSemVer(currentVersion, tagName) < 0) {
                UpdateCheckResult.UpdateAvailable(info)
            } else {
                UpdateCheckResult.UpToDate(currentVersion, tagName)
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error("Couldn't read release details: ${e.message ?: "invalid response"}")
        }
    }

    suspend fun checkForUpdates(currentVersion: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(AppInfo.LATEST_RELEASE_API_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Glidovo-Android/$currentVersion")
                cachedETag?.let { setRequestProperty("If-None-Match", it) }
            }

            when (val code = conn.responseCode) {
                HttpURLConnection.HTTP_OK -> {
                    conn.getHeaderField("ETag")?.let { cachedETag = it }
                    val text = conn.inputStream.bufferedReader().use { it.readText() }
                    parseReleaseJson(text, currentVersion)
                }
                HttpURLConnection.HTTP_NOT_MODIFIED -> {
                    val info = cachedResult
                    if (info == null) {
                        UpdateCheckResult.NoReleasePublished
                    } else if (compareSemVer(currentVersion, info.tagName) < 0) {
                        UpdateCheckResult.UpdateAvailable(info)
                    } else {
                        UpdateCheckResult.UpToDate(currentVersion, info.tagName)
                    }
                }
                HttpURLConnection.HTTP_NOT_FOUND -> UpdateCheckResult.NoReleasePublished
                403, 429 -> UpdateCheckResult.RateLimited("GitHub rate limit reached. Please try again in a few minutes.")
                else -> UpdateCheckResult.Error("Server returned HTTP $code.")
            }
        } catch (_: IOException) {
            UpdateCheckResult.Error("No internet connection or GitHub is unreachable.")
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.message ?: "Unexpected error while checking for updates.")
        } finally {
            conn?.disconnect()
        }
    }
}
