package io.github.minhhoang2608.devcaption

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LogoAssetsTest {
  private val root = File(System.getProperty("repo.root") ?: "..")
  private val res = File(root, "app/src/main/res")
  private val logo = File(root, "docs/design/logo/android")

  private val targets =
    mapOf(
      "ic_launcher_background.xml" to "drawable",
      "ic_launcher_foreground.xml" to "drawable",
      "ic_launcher_monochrome.xml" to "drawable",
      "ic_notification.xml" to "drawable",
      "ic_launcher.xml" to "mipmap-anydpi-v26",
    )

  @Test
  fun logoFilesMatchDesignByteForByte() {
    targets.forEach { (name, dir) ->
      assertEquals(name, File(logo, name).readText(), File(res, "$dir/$name").readText())
    }
    // The round icon uses the same adaptive layers as ic_launcher.
    assertEquals(
      File(logo, "ic_launcher.xml").readText(),
      File(res, "mipmap-anydpi-v26/ic_launcher_round.xml").readText(),
    )
  }

  @Test
  fun launcherHasMonochromeLayer() {
    assertTrue("<monochrome" in File(res, "mipmap-anydpi-v26/ic_launcher.xml").readText())
  }

  @Test
  fun noOldGreenColoursRemain() {
    val old =
      "#00a86b #006b44 #007a4e #04140d #0a1d15 #0a2118 #0b2a1d #1e3a2e #3fd69b #bfe8d4 #e6f2ec #e8f7f0 #f3fbf7"
        .split(" ")
    res
      .walkTopDown()
      .filter { it.isFile }
      .forEach { f ->
        val text = f.readText().lowercase()
        old.forEach { assertTrue("${f.name} contains $it", it !in text) }
      }
  }

  @Test
  fun liveNotificationUsesMonochromeIcon() {
    val src =
      File(root, "app/src/main/java/io/github/minhhoang2608/devcaption/service/LiveNotification.kt")
    assertTrue(".setSmallIcon(R.drawable.ic_notification)" in src.readText())
  }
}
