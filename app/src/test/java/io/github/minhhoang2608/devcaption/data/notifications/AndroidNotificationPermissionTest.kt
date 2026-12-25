package io.github.minhhoang2608.devcaption.data.notifications

import android.Manifest
import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AndroidNotificationPermissionTest {
  private val app: Application = ApplicationProvider.getApplicationContext()

  @Test
  fun below33_noAskAndGranted() {
    val p = AndroidNotificationPermission(app, sdkInt = 32)
    assertFalse(p.needsRuntimeAsk())
    assertTrue(p.isGranted())
  }

  @Test
  fun api34_followsTheSystemPermission() {
    val p = AndroidNotificationPermission(app, sdkInt = 34)
    assertTrue(p.needsRuntimeAsk())
    shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
    assertFalse(p.isGranted())
    shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    assertTrue(p.isGranted())
  }
}
