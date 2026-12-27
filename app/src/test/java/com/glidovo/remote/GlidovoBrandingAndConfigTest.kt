package com.glidovo.remote

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.glidovo.remote.core.settings.AppInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GlidovoBrandingAndConfigTest {

    @Test
    fun `centralised AppInfo matches official Glidovo identity and GitHub URLs`() {
        assertEquals("Glidovo", AppInfo.APP_NAME)
        assertEquals("Wireless control. Effortless connectivity.", AppInfo.TAGLINE)
        assertEquals("Manjit Golconda", AppInfo.DEVELOPER_NAME)
        assertEquals("ManjitGolconda Labs", AppInfo.ORGANISATION)
        assertEquals("Developer & Maintainer", AppInfo.DEVELOPER_ROLE)
        assertEquals("Software Engineering", AppInfo.ORGANISATIONAL_UNIT)
        assertEquals("Hyderabad, Telangana, India", AppInfo.LOCATION)
        assertEquals("manjitgolconda", AppInfo.GITHUB_USERNAME)
        assertEquals("manjitgolconda/Glidovo", AppInfo.GITHUB_REPOSITORY)
        assertEquals("https://github.com/manjitgolconda/Glidovo", AppInfo.REPOSITORY_URL)
        assertEquals(
            "https://github.com/manjitgolconda/Glidovo/releases/latest/download/Glidovo.apk",
            AppInfo.DIRECT_APK_DOWNLOAD_URL
        )
        assertEquals(
            "https://api.github.com/repos/manjitgolconda/Glidovo/releases/latest",
            AppInfo.LATEST_RELEASE_API_URL
        )
        assertEquals("Glidovo", AppInfo.HID_NAME)
        assertEquals("Glidovo Wireless Mouse and Keyboard", AppInfo.HID_DESCRIPTION)
        assertEquals("ManjitGolconda Labs", AppInfo.HID_PROVIDER)
        assertTrue(AppInfo.COPYRIGHT_NOTICE.contains("Manjit Golconda"))
    }

    @Test
    fun `share text uses official Glidovo download URL and excludes upstream references`() {
        val share = AppInfo.buildShareText()
        assertTrue(share.contains("Glidovo"))
        assertTrue(share.contains(AppInfo.DIRECT_APK_DOWNLOAD_URL))
        assertTrue(share.contains("ManjitGolconda Labs"))
        assertFalse(share.contains("prajwal032004", ignoreCase = true))
        assertFalse(share.contains("hid-remote", ignoreCase = true))
        assertFalse(share.contains("AirLink", ignoreCase = true))
    }

    @Test
    fun `openExternalUri handles null, blank, and invalid URLs safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertFalse(AppInfo.openExternalUri(context, null))
        assertFalse(AppInfo.openExternalUri(context, ""))
        assertFalse(AppInfo.openExternalUri(context, "   "))
        assertFalse(AppInfo.openExternalUri(context, "javascript:alert(1)"))
        assertFalse(AppInfo.openExternalUri(context, "not-a-valid-uri"))
    }

    @Test
    fun `bundled THIRD_PARTY_NOTICES preserves upstream MIT licence and Glidovo copyright`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val text = context.assets.open(AppInfo.THIRD_PARTY_NOTICES_ASSET).bufferedReader().use { it.readText() }
        assertTrue(text.contains("Manjit Golconda"))
        assertTrue(text.contains("MIT License"))
        assertTrue(text.contains("Copyright (c) 2026 Prajwal A B (github.com/prajwal032004)"))
        assertTrue(text.contains("ZXing Core"))
    }

    @Test
    fun `manifest declares only required permissions and non-exported FileProvider`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Glidovo", context.getString(R.string.app_name))
        assertEquals("Wireless control. Effortless connectivity.", context.getString(R.string.app_tagline))

        val info = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS or PackageManager.GET_PROVIDERS
        )
        val perms = info.requestedPermissions?.toSet().orEmpty()
        assertFalse(perms.contains(Manifest.permission.READ_EXTERNAL_STORAGE))
        assertFalse(perms.contains(Manifest.permission.WRITE_EXTERNAL_STORAGE))
        assertFalse(perms.contains(Manifest.permission.RECORD_AUDIO))
        assertFalse(perms.contains(Manifest.permission.READ_CONTACTS))
        assertFalse(perms.contains(Manifest.permission.ACCESS_NETWORK_STATE))
        assertFalse(perms.contains(Manifest.permission.ACCESS_WIFI_STATE))
        assertFalse(perms.contains(Manifest.permission.CHANGE_WIFI_MULTICAST_STATE))
        assertFalse(perms.contains(Manifest.permission.CAMERA))
        assertTrue(perms.contains(Manifest.permission.BLUETOOTH_CONNECT))
        assertTrue(perms.contains(Manifest.permission.INTERNET))

        val fp = info.providers?.firstOrNull { it.authority == "${context.packageName}.fileprovider" }
        assertTrue("FileProvider must be registered", fp != null)
        assertFalse("FileProvider must NOT be exported", fp!!.exported)
    }
}
