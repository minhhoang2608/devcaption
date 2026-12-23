package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionScheme
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionScheme
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class UsageChartTest {
  private fun contrast(a: Color, b: Color): Float {
    val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
    return (hi + 0.05f) / (lo + 0.05f)
  }

  @Test
  fun todayHasTheStrongerColourInBothModes() {
    for ((scheme, colors) in
      listOf(
        lightDevCaptionScheme() to lightDevCaptionColors(),
        darkDevCaptionScheme() to darkDevCaptionColors(),
      )) {
      val today = barColors(true, scheme, colors)
      val other = barColors(false, scheme, colors)
      assertEquals(colors.gradStart to colors.gradEnd, today)
      assertEquals(scheme.primaryContainer to scheme.primaryContainer, other)
      for (c in today.toList()) {
        assertTrue(contrast(c, colors.surface) >= 3f)
        assertTrue(contrast(c, colors.surface) > contrast(other.first, colors.surface))
      }
    }
    // In light mode stronger means darker.
    val light = lightDevCaptionScheme()
    val today = barColors(true, light, lightDevCaptionColors())
    assertTrue(today.first.luminance() < light.primaryContainer.luminance())
    assertTrue(today.second.luminance() < light.primaryContainer.luminance())
  }

  @Test
  fun numbersOnTheCardAndTilesReach4_5() {
    for ((scheme, colors) in
      listOf(
        lightDevCaptionScheme() to lightDevCaptionColors(),
        darkDevCaptionScheme() to darkDevCaptionColors(),
      )) {
      val pairs =
        listOf(
          scheme.onSurface to scheme.surface,
          scheme.onSurfaceVariant to scheme.surface,
          colors.onWarning to colors.warning,
          colors.onContainerAlt to colors.containerAlt,
          colors.onAlert to colors.alert,
          scheme.onPrimaryContainer to scheme.primaryContainer,
        )
      pairs.forEach { (text, background) -> assertTrue(contrast(text, background) >= 4.5f) }
    }
  }

  @Test
  fun barHeightsFollowTheBusiestDay() {
    assertEquals(126.dp, barHeight(291, 291))
    assertEquals(63.dp, barHeight(50, 100))
    assertEquals(6.dp, barHeight(1, 291))
    assertEquals(0.dp, barHeight(0, 291))
    assertEquals(0.dp, barHeight(0, 0))
  }
}
