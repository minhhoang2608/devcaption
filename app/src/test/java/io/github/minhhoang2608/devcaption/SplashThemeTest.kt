package io.github.minhhoang2608.devcaption

import android.content.ComponentName
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SplashThemeTest {
  private val app: DevCaptionApp = ApplicationProvider.getApplicationContext()

  @Test
  fun mainActivityStartsWithSplashThemeAndAppThemeStaysDefault() {
    val pm = app.packageManager
    val activity = pm.getActivityInfo(ComponentName(app, MainActivity::class.java), 0)
    assertEquals(R.style.Theme_DevCaption_Starting, activity.theme)
    assertEquals(R.style.Theme_DevCaption, pm.getApplicationInfo(app.packageName, 0).theme)
  }

  @Test
  fun postSplashThemeSetsWindowBackground() {
    val activity = Robolectric.buildActivity(MainActivity::class.java).create().get()
    val tv = android.util.TypedValue()
    assertEquals(true, activity.theme.resolveAttribute(android.R.attr.windowBackground, tv, true))
    assertNotNull(tv)
    assertEquals(activity.getColor(R.color.window_bg), tv.data)
  }
}
