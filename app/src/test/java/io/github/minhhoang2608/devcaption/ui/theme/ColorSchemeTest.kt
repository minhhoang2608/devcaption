package io.github.minhhoang2608.devcaption.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ColorSchemeTest {
  @Test
  fun dark_usesDesignTokens() {
    val s = darkDevCaptionScheme()
    assertEquals(Color(0xFF04140D), s.background)
    assertEquals(Color(0xFF3FD69B), s.primary)
    assertEquals(Color(0xFF0B2A1D), s.primaryContainer)
  }

  @Test
  fun light_usesDesignTokens() {
    val s = lightDevCaptionScheme()
    assertEquals(Color(0xFF00A86B), s.primary)
    assertEquals(Color(0xFFE8F7F0), s.primaryContainer)
  }

  @Test
  fun light_tabIndicatorUsesPrimaryContainer() {
    val s = lightDevCaptionScheme()
    assertEquals(Color(0xFFE8F7F0), s.secondaryContainer)
    assertEquals(Color(0xFF006B44), s.onSecondaryContainer)
    assertEquals(s.onPrimaryContainer, s.onSecondaryContainer)
    assertEquals(Color.White, s.surfaceContainer)
  }

  @Test
  fun dark_tabIndicatorUsesPrimaryContainer() {
    val s = darkDevCaptionScheme()
    assertEquals(Color(0xFF0B2A1D), s.secondaryContainer)
    assertEquals(Color(0xFF3FD69B), s.onSecondaryContainer)
    assertEquals(s.onPrimaryContainer, s.onSecondaryContainer)
    assertEquals(Color(0xFF0A2118), s.surfaceContainer)
  }

  @Test
  fun dark_chipsAndStatBarUseDarkTokens() {
    val s = darkDevCaptionScheme()
    assertEquals(Color(0xFF0A2118), s.surfaceVariant)
    assertEquals(Color(0xFF1E3A2E), s.outline)
    assertNotEquals(Color(0xFF49454F), s.surfaceVariant)
  }

  @Test
  fun light_noRoleFallsBackToBaseline() =
    assertNoBaseline(lightDevCaptionScheme(), lightColorScheme())

  @Test
  fun dark_noRoleFallsBackToBaseline() = assertNoBaseline(darkDevCaptionScheme(), darkColorScheme())

  private fun roles(s: ColorScheme): Map<String, Color> =
    mapOf(
      "primary" to s.primary,
      "onPrimary" to s.onPrimary,
      "primaryContainer" to s.primaryContainer,
      "onPrimaryContainer" to s.onPrimaryContainer,
      "inversePrimary" to s.inversePrimary,
      "secondary" to s.secondary,
      "onSecondary" to s.onSecondary,
      "secondaryContainer" to s.secondaryContainer,
      "onSecondaryContainer" to s.onSecondaryContainer,
      "tertiary" to s.tertiary,
      "onTertiary" to s.onTertiary,
      "tertiaryContainer" to s.tertiaryContainer,
      "onTertiaryContainer" to s.onTertiaryContainer,
      "background" to s.background,
      "onBackground" to s.onBackground,
      "surface" to s.surface,
      "onSurface" to s.onSurface,
      "surfaceVariant" to s.surfaceVariant,
      "onSurfaceVariant" to s.onSurfaceVariant,
      "surfaceTint" to s.surfaceTint,
      "inverseSurface" to s.inverseSurface,
      "inverseOnSurface" to s.inverseOnSurface,
      "outline" to s.outline,
      "outlineVariant" to s.outlineVariant,
      "surfaceBright" to s.surfaceBright,
      "surfaceDim" to s.surfaceDim,
      "surfaceContainerLowest" to s.surfaceContainerLowest,
      "surfaceContainerLow" to s.surfaceContainerLow,
      "surfaceContainer" to s.surfaceContainer,
      "surfaceContainerHigh" to s.surfaceContainerHigh,
      "surfaceContainerHighest" to s.surfaceContainerHighest,
    )

  private fun assertNoBaseline(actual: ColorScheme, baseline: ColorScheme) {
    val base = roles(baseline).values.filter { it != Color.White && it != Color.Black }.toSet()
    roles(actual).forEach { (name, c) -> assertTrue(c !in base, "$name falls back to baseline $c") }
  }
}
