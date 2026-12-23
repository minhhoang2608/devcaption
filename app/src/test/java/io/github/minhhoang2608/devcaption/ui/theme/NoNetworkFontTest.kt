package io.github.minhhoang2608.devcaption.ui.theme

import java.io.File
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NoNetworkFontTest {
  private val banned =
    listOf(
      "GoogleFont",
      "ui-text-google-fonts",
      "com.google.android.gms.fonts",
      "font_certs",
      "fontProviderAuthority",
    )

  private val skipped = setOf("NoNetworkFontTest.kt")

  @Test
  fun noDownloadableFontsAnywhere() {
    val root = File(System.getProperty("user.dir"))
    val files =
      root
        .resolve("src")
        .walkTopDown()
        .filter { it.isFile && it.name !in skipped }
        .plus(
          listOf(root.resolve("build.gradle.kts"), root.resolve("../gradle/libs.versions.toml"))
        )
        .filter { it.isFile && it.extension in setOf("kt", "xml", "kts", "toml") }
    val hits =
      files
        .flatMap { f ->
          val t = f.readText()
          banned.filter { it in t }.map { "${f.path}: $it" }
        }
        .toList()
    assertTrue(hits.isEmpty(), "network font found: $hits")
  }
}
