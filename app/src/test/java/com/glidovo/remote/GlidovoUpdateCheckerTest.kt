package com.glidovo.remote

import com.glidovo.remote.core.settings.AppInfo
import com.glidovo.remote.core.update.GlidovoUpdateChecker
import com.glidovo.remote.core.update.UpdateCheckResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GlidovoUpdateCheckerTest {

    @Test
    fun `compareSemVer handles v prefixes and debug suffixes`() {
        assertTrue(GlidovoUpdateChecker.compareSemVer("1.0.0", "v1.0.1") < 0)
        assertTrue(GlidovoUpdateChecker.compareSemVer("1.0.0-debug", "v1.2.0") < 0)
        assertEquals(0, GlidovoUpdateChecker.compareSemVer("1.0.0-debug", "v1.0.0"))
        assertTrue(GlidovoUpdateChecker.compareSemVer("1.1.0", "v1.0.9") > 0)
    }

    @Test
    fun `parseReleaseJson detects newer stable release and selects Glidovo apk asset`() {
        val json = """
            {
              "tag_name": "v1.1.0",
              "name": "Glidovo v1.1.0",
              "body": "Improved air mouse calibration.",
              "published_at": "2027-01-10T10:00:00Z",
              "html_url": "https://github.com/manjitgolconda/Glidovo/releases/tag/v1.1.0",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "Glidovo.apk",
                  "size": 2700000,
                  "browser_download_url": "https://github.com/manjitgolconda/Glidovo/releases/download/v1.1.0/Glidovo.apk"
                }
              ]
            }
        """.trimIndent()
        val result = GlidovoUpdateChecker.parseReleaseJson(json, "1.0.0")
        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        val rel = (result as UpdateCheckResult.UpdateAvailable).release
        assertEquals("v1.1.0", rel.tagName)
        assertEquals("2027-01-10", rel.publishedAt)
        assertEquals(2_700_000L, rel.assetSizeBytes)
        assertTrue(rel.downloadUrl.endsWith("/Glidovo.apk"))
    }

    @Test
    fun `parseReleaseJson ignores drafts and prereleases`() {
        val draft = """{"tag_name":"v2.0.0","draft":true,"prerelease":false}"""
        val pre = """{"tag_name":"v2.0.0-beta","draft":false,"prerelease":true}"""
        assertEquals(UpdateCheckResult.NoReleasePublished, GlidovoUpdateChecker.parseReleaseJson(draft, "1.0.0"))
        assertEquals(UpdateCheckResult.NoReleasePublished, GlidovoUpdateChecker.parseReleaseJson(pre, "1.0.0"))
    }

    @Test
    fun `parseReleaseJson reports up to date and falls back to official URL when assets empty`() {
        val json = """{"tag_name":"v1.0.0","draft":false,"prerelease":false,"assets":[]}"""
        val res = GlidovoUpdateChecker.parseReleaseJson(json, "1.0.0")
        assertEquals(UpdateCheckResult.UpToDate("1.0.0", "v1.0.0"), res)

        val newerNoAsset = """{"tag_name":"v1.0.2","draft":false,"prerelease":false,"assets":[]}"""
        val res2 = GlidovoUpdateChecker.parseReleaseJson(newerNoAsset, "1.0.0") as UpdateCheckResult.UpdateAvailable
        assertEquals(AppInfo.DIRECT_APK_DOWNLOAD_URL, res2.release.downloadUrl)
    }

    @Test
    fun `parseReleaseJson handles malformed JSON gracefully`() {
        val res = GlidovoUpdateChecker.parseReleaseJson("{not-json", "1.0.0")
        assertTrue(res is UpdateCheckResult.Error)
    }
}
