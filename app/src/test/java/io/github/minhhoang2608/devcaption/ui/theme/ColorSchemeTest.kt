package io.github.minhhoang2608.devcaption.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ColorSchemeTest {
  @Test
  fun light_usesDesignTokens() {
    val s = lightDevCaptionScheme()
    assertEquals(Color(0xFF1D5BD6), s.primary)
    assertEquals(Color(0xFFFFFFFF), s.onPrimary)
    assertEquals(Color(0xFFBFDAFF), s.primaryContainer)
    assertEquals(Color(0xFF123F94), s.onPrimaryContainer)
    assertEquals(s.primaryContainer, s.secondaryContainer)
    assertEquals(s.onPrimaryContainer, s.onSecondaryContainer)
    assertEquals(Color(0xFFD9D6FF), s.tertiaryContainer)
    assertEquals(Color(0xFF3A349C), s.onTertiaryContainer)
    assertEquals(Color(0xFFEEF5FF), s.background)
    assertEquals(Color(0xFFFFFFFF), s.surface)
    assertEquals(Color(0xFFFFFFFF), s.surfaceContainer)
    assertEquals(Color(0xFF0F1B33), s.onSurface)
    assertEquals(Color(0xFF0F1B33), s.onBackground)
    assertEquals(Color(0xFF4B5A75), s.onSurfaceVariant)
    assertEquals(Color(0xFF4B5A75), s.outline)
    assertEquals(Color(0xFFDCE5F2), s.outlineVariant)
    assertEquals(Color(0xFFEEF3FB), s.surfaceVariant)
    assertEquals(Color(0xFFFFDDE8), s.errorContainer)
    assertEquals(Color(0xFF8A1C46), s.onErrorContainer)
    assertEquals(Color(0xFF0F1B33), s.inverseSurface)
    assertEquals(Color(0xFFFFFFFF), s.inverseOnSurface)
    assertEquals(Color(0xFF8FC0FF), s.inversePrimary)
  }

  @Test
  fun dark_usesDesignTokens() {
    val s = darkDevCaptionScheme()
    assertEquals(Color(0xFF8FC0FF), s.primary)
    assertEquals(Color(0xFF0A1A3F), s.onPrimary)
    assertEquals(Color(0xFF1E427A), s.primaryContainer)
    assertEquals(Color(0xFFD3E6FF), s.onPrimaryContainer)
    assertEquals(s.primaryContainer, s.secondaryContainer)
    assertEquals(s.onPrimaryContainer, s.onSecondaryContainer)
    assertEquals(Color(0xFF38387A), s.tertiaryContainer)
    assertEquals(Color(0xFFDEDDFF), s.onTertiaryContainer)
    assertEquals(Color(0xFF111A30), s.background)
    assertEquals(Color(0xFF1E2A44), s.surface)
    assertEquals(Color(0xFF1E2A44), s.surfaceContainer)
    assertEquals(Color(0xFFEDF3FF), s.onSurface)
    assertEquals(Color(0xFFEDF3FF), s.onBackground)
    assertEquals(Color(0xFFB4C1D8), s.onSurfaceVariant)
    assertEquals(Color(0xFFB4C1D8), s.outline)
    assertEquals(Color(0xFF38476A), s.outlineVariant)
    assertEquals(Color(0xFF101829), s.surfaceVariant)
    assertEquals(Color(0xFF5A273F), s.errorContainer)
    assertEquals(Color(0xFFFFC7DA), s.onErrorContainer)
    assertEquals(Color(0xFFEDF3FF), s.inverseSurface)
    assertEquals(Color(0xFF1E2A44), s.inverseOnSurface)
    assertEquals(Color(0xFF1D5BD6), s.inversePrimary)
  }

  @Test
  fun lightExtraTokens() {
    val c = lightDevCaptionColors()
    assertEquals(
      listOf(0xFFD6E8FF, 0xFFEEF5FF, 0xFFE6E6FF, 0xFF1F6FEB, 0xFF5B5FE8, 0xFFFFFFFF).map(::Color),
      listOf(c.bgTop, c.bgMid, c.bgBottom, c.gradStart, c.gradEnd, c.onGrad),
    )
    assertEquals(
      listOf(
          0xFFD9D6FF,
          0xFF3A349C,
          0xFFFFDDE8,
          0xFF8A1C46,
          0xFFFFEDB3,
          0xFF644600,
          0xFFD2F0DF,
          0xFF0B5138,
          0xFFDCE5F2,
          0xFFEEF3FB,
        )
        .map(::Color),
      listOf(
        c.containerAlt,
        c.onContainerAlt,
        c.alert,
        c.onAlert,
        c.warning,
        c.onWarning,
        c.success,
        c.onSuccess,
        c.divider,
        c.codeBg,
      ),
    )
  }

  @Test
  fun darkExtraTokens() {
    val c = darkDevCaptionColors()
    assertEquals(
      listOf(0xFF12264A, 0xFF111A30, 0xFF171731, 0xFF7DB8FF, 0xFFA3A6FF, 0xFF0A1A3F).map(::Color),
      listOf(c.bgTop, c.bgMid, c.bgBottom, c.gradStart, c.gradEnd, c.onGrad),
    )
    assertEquals(
      listOf(
          0xFF38387A,
          0xFFDEDDFF,
          0xFF5A273F,
          0xFFFFC7DA,
          0xFF4C3C13,
          0xFFFFE29A,
          0xFF1F4735,
          0xFFAEEFD0,
          0xFF38476A,
          0xFF101829,
        )
        .map(::Color),
      listOf(
        c.containerAlt,
        c.onContainerAlt,
        c.alert,
        c.onAlert,
        c.warning,
        c.onWarning,
        c.success,
        c.onSuccess,
        c.divider,
        c.codeBg,
      ),
    )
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
