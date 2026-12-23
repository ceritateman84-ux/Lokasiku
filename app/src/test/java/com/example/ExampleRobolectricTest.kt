package com.example

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.example.service.LocationSharingService
import com.example.sos.SosHelper
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `notification vector icon loads and channel setup succeeds`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val icon = ContextCompat.getDrawable(context, R.drawable.ic_notification)
    assertNotNull("Expected ic_notification drawable to load", icon)
    SosHelper.ensureNotificationChannel(context, "Test Alerts", "Channel test")
  }

  @Test
  fun `location service start safely skips when permission missing`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertFalse(LocationSharingService.hasForegroundLocationPermission(context))
    LocationSharingService.start(context)
  }
}
