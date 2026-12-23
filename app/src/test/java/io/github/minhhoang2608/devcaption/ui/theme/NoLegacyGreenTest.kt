package io.github.minhhoang2608.devcaption.ui.theme

import java.io.File
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NoLegacyGreenTest {
  private val legacy = listOf("00a86b", "3fd69b", "e8f7f0", "006b44", "04140d", "0b2a1d", "0a2118")

  /** Launcher icon vectors are replaced by #436 (new logo); until then they are skipped. */
  private val skipped = setOf("ic_launcher_background.xml", "ic_launcher_foreground.xml")

  @Test
  fun noLegacyGreenInAppSources() {
    val src = File(System.getProperty("user.dir"), "src")
    assertTrue(src.isDirectory, "app/src not found from ${System.getProperty("user.dir")}")
    val hits =
      src
        .walkTopDown()
        .filter { it.isFile && it.name !in skipped && it.name != "NoLegacyGreenTest.kt" }
        .filter { f ->
          val ext = f.extension
          ext in setOf("kt", "xml", "kts", "json", "md", "txt")
        }
        .flatMap { f ->
          val t = f.readText().lowercase()
          legacy.filter { it in t }.map { "${f.path}: $it" }
        }
        .toList()
    assertTrue(hits.isEmpty(), "legacy green found: $hits")
  }
}
