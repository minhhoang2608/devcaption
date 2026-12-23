package io.github.minhhoang2608.devcaption.ui.theme

import java.io.File
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FontLicenseAssetTest {
  private val main = File(System.getProperty("user.dir")).resolve("src/main")

  @Test
  fun licenseIsBundledAsAsset() {
    val f = main.resolve("assets/licenses/be-vietnam-pro-OFL.txt")
    assertTrue(f.isFile && f.length() > 0)
    assertTrue("Open Font License" in f.readText())
  }

  @Test
  fun fontFilesAreInResFont() {
    for (n in listOf("be_vietnam_pro_semibold.ttf", "be_vietnam_pro_bold.ttf")) assertTrue(
      main.resolve("res/font/$n").isFile
    )
  }
}
