package io.github.minhhoang2608.devcaption.ui.settings

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.AppContainer
import io.github.minhhoang2608.devcaption.BuildConfig
import io.github.minhhoang2608.devcaption.data.AndroidAppVersionInfo
import io.github.minhhoang2608.devcaption.data.fake.FakeAppVersionInfo
import io.github.minhhoang2608.devcaption.data.fake.FakeKeyCheckHistory
import io.github.minhhoang2608.devcaption.data.settings.DataStoreKeyCheckHistory
import io.github.minhhoang2608.devcaption.domain.KeyStatus
import io.github.minhhoang2608.devcaption.domain.ModelRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsLabelsTest {
  private val app: Application = ApplicationProvider.getApplicationContext()

  @Test
  fun versionIsReadFromTheInstalledPackage() {
    shadowOf(app.packageManager).getInternalMutablePackageInfo(app.packageName).apply {
      versionName = "9.8.7-test"
      longVersionCode = 4321
    }
    val info = AndroidAppVersionInfo(app)
    val suffix = if (BuildConfig.GIT_SHA.isEmpty()) "" else " · ${BuildConfig.GIT_SHA}"
    assertEquals("9.8.7-test", info.versionName)
    assertEquals(4321L, info.versionCode)
    assertEquals("DevCaption 9.8.7-test (4321)" + suffix, appVersionLine(app.resources, info))
  }

  @Test
  fun versionLineOfTheFake() {
    assertEquals(
      "DevCaption 1.0.0-rc.7 (8) · 5cbc5f9",
      appVersionLine(app.resources, FakeAppVersionInfo()),
    )
  }

  @Test
  fun anotherCommitChangesTheLine() {
    assertEquals(
      "DevCaption 1.0.0-rc.7 (8) · abc1234",
      appVersionLine(app.resources, FakeAppVersionInfo(commit = "abc1234")),
    )
  }

  @Test
  fun versionLineWithoutCommit() {
    for (blank in listOf("", "  ")) {
      val line = appVersionLine(app.resources, FakeAppVersionInfo(commit = blank))
      assertEquals("DevCaption 1.0.0-rc.7 (8)", line)
    }
  }

  @Test
  fun commitComesFromBuildConfig() {
    assertEquals(BuildConfig.GIT_SHA, AndroidAppVersionInfo(app).commit)
    assertTrue(Regex("([0-9a-f]{7})?").matches(BuildConfig.GIT_SHA))
  }

  @Test
  fun keyStatusAndModelRoleLabels() {
    assertEquals(
      listOf("Hợp lệ", "Chưa có", "Không hợp lệ", "Chưa kiểm tra"),
      KeyStatus.entries.map { app.getString(it.labelRes) },
    )
    assertEquals(
      listOf("Đang dùng", "Dự phòng"),
      ModelRole.entries.map { app.getString(it.labelRes) },
    )
  }

  @Test
  fun containerUsesRealClassesOnlyOutsideE2e() {
    val real = AppContainer(app, isE2E = false)
    assertTrue(real.appVersionInfo is AndroidAppVersionInfo)
    assertTrue(real.keyCheckHistory is DataStoreKeyCheckHistory)
    val e2e = AppContainer(app, isE2E = true)
    assertTrue(e2e.appVersionInfo is FakeAppVersionInfo)
    assertTrue(e2e.keyCheckHistory is FakeKeyCheckHistory)
  }
}
