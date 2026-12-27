package com.glidovo.remote

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.glidovo.remote.core.settings.AppInfo
import com.glidovo.remote.core.share.GlidovoShareHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GlidovoShareAndQrTest {

    @Test
    fun `generateQrBitmap creates square bitmap with black and white modules`() {
        val bmp = GlidovoShareHelper.generateQrBitmap(AppInfo.DIRECT_APK_DOWNLOAD_URL, 256)
        assertEquals(256, bmp.width)
        assertEquals(256, bmp.height)
        var hasBlack = false
        var hasWhite = false
        for (y in 0 until bmp.height step 4) {
            for (x in 0 until bmp.width step 4) {
                when (bmp.getPixel(x, y)) {
                    Color.BLACK -> hasBlack = true
                    Color.WHITE -> hasWhite = true
                }
            }
        }
        assertTrue("QR bitmap must contain dark modules", hasBlack)
        assertTrue("QR bitmap must contain light quiet zone", hasWhite)
    }

    @Test
    fun `copyDownloadLink copies official APK URL and returns confirmation`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val message = GlidovoShareHelper.copyDownloadLink(context)
        assertEquals("Download link copied!", message)
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        assertEquals(AppInfo.DIRECT_APK_DOWNLOAD_URL, cm.primaryClip?.getItemAt(0)?.text?.toString())
    }

    @Test
    fun `buildShareLinkIntent uses ACTION_SEND chooser with exact Glidovo text`() {
        val chooser = GlidovoShareHelper.buildShareLinkIntent()
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        val inner = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
        assertEquals(Intent.ACTION_SEND, inner?.action)
        assertEquals("text/plain", inner?.type)
        assertEquals(AppInfo.buildShareText(), inner?.getStringExtra(Intent.EXTRA_TEXT))
    }
}
