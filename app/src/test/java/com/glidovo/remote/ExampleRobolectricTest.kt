package com.glidovo.remote

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.glidovo.remote.core.settings.AppInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Glidovo", appName)
    assertEquals("Manjit Golconda", AppInfo.DEVELOPER_NAME)
    assertEquals("ManjitGolconda Labs", AppInfo.ORGANISATION)
    assertEquals("Wireless control. Effortless connectivity.", AppInfo.TAGLINE)
    assertEquals("com.glidovo.remote.debug", BuildConfig.APPLICATION_ID)
    assertTrue(BuildConfig.VERSION_NAME.startsWith("1.1.1"))
  }
}
