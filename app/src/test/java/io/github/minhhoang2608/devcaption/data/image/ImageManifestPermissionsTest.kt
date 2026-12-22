package io.github.minhhoang2608.devcaption.data.image

import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ImageManifestPermissionsTest {
  @Test
  fun noCameraOrStorageReadPermission() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val requested =
      app.packageManager
        .getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
        .requestedPermissions
        .orEmpty()
        .toList()
    val forbidden =
      listOf(
        "android.permission.CAMERA",
        "android.permission.READ_EXTERNAL_STORAGE",
        "android.permission.WRITE_EXTERNAL_STORAGE",
        "android.permission.READ_MEDIA_IMAGES",
        "android.permission.READ_MEDIA_VISUAL_USER_SELECTED",
      )
    assertTrue("found: ${requested.filter { it in forbidden }}", requested.none { it in forbidden })
  }
}
