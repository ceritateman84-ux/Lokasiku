package com.example

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.example.service.LocationSharingService
import com.example.sos.SosHelper
import com.example.util.LokasikuIdUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

  @Test
  fun `lokasiku id is deterministic unique per whatsapp number and round-trips`() {
    val idFromLocal = LokasikuIdUtils.encodeFromPhone("081234567890")
    val idFromPlus = LokasikuIdUtils.encodeFromPhone("+62 812-3456-7890")
    val idFromBare = LokasikuIdUtils.encodeFromPhone("6281234567890")
    val idDifferent = LokasikuIdUtils.encodeFromPhone("081234567891")

    assertTrue("Expected LK- prefix", idFromLocal.startsWith("LK-"))
    assertEquals(idFromLocal, idFromPlus)
    assertEquals(idFromLocal, idFromBare)
    assertNotEquals("Different WA numbers must have different IDs", idFromLocal, idDifferent)

    assertEquals("6281234567890", LokasikuIdUtils.decodeToPhone(idFromLocal))
    assertEquals("6281234567890", LokasikuIdUtils.decodeToPhone(idFromLocal.lowercase().replace("-", " ")))
    assertEquals("6281234567890", LokasikuIdUtils.resolveTargetPhone(idFromLocal))
    assertEquals("6281234567890", LokasikuIdUtils.resolveTargetPhone("0812-3456-7890"))

    // Flip checksum char to simulate typo
    val lastChar = idFromLocal.last()
    val wrongLast = if (lastChar == '0') '1' else '0'
    val typoId = idFromLocal.dropLast(1) + wrongLast
    assertNull("Typo ID must fail checksum validation", LokasikuIdUtils.decodeToPhone(typoId))
  }
}
