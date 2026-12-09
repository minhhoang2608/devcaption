package io.github.minhhoang2608.devcaption.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.R
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LauncherIconTest {
  @Test
  fun appInfoUsesLauncherIcon_andResourcesExist() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals(R.mipmap.ic_launcher, context.applicationInfo.icon)
    assertEquals(
      "ic_launcher_round",
      context.resources.getResourceEntryName(R.mipmap.ic_launcher_round),
    )
    assertEquals(
      "ic_notification",
      context.resources.getResourceEntryName(R.drawable.ic_notification),
    )
  }

  @Test
  fun manifestReferencesBothLauncherIcons() {
    val manifest = File("src/main/AndroidManifest.xml").readText()
    assertTrue(manifest.contains("android:icon=\"@mipmap/ic_launcher\""))
    assertTrue(manifest.contains("android:roundIcon=\"@mipmap/ic_launcher_round\""))
  }
}
