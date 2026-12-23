package io.github.minhhoang2608.devcaption.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.pow
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ContrastTest {
  private fun lin(v: Float) = if (v <= 0.03928f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)

  private fun lum(c: Color) = 0.2126 * lin(c.red) + 0.7152 * lin(c.green) + 0.0722 * lin(c.blue)

  private fun ratio(a: Color, b: Color): Double {
    val x = lum(a)
    val y = lum(b)
    return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
  }

  private fun check(mode: String, pairs: List<Triple<String, Color, Color>>) =
    pairs.forEach { (name, fg, bg) ->
      assertTrue(ratio(fg, bg) >= 4.5, "$mode $name ${"%.2f".format(ratio(fg, bg))} < 4.5")
    }

  private fun pairs(c: DevCaptionColors, s: androidx.compose.material3.ColorScheme) = buildList {
    for ((n, bg) in
      listOf(
        "surface" to c.surface,
        "bgTop" to c.bgTop,
        "bgMid" to c.bgMid,
        "bgBottom" to c.bgBottom,
      )) {
      add(Triple("ink/$n", s.onSurface, bg))
      add(Triple("muted/$n", s.onSurfaceVariant, bg))
      add(Triple("primary/$n", s.primary, bg))
      // Speaker names stand on the newest caption's card and on the gradient; the letter of an
      // avatar is the surface colour on the speaker colour, the same pair as speaker/surface.
      c.speakers.forEachIndexed { i, sp -> add(Triple("speaker-${i + 1}/$n", sp, bg)) }
    }
    add(Triple("onGrad/gradStart", c.onGrad, c.gradStart))
    add(Triple("onGrad/gradEnd", c.onGrad, c.gradEnd))
    add(Triple("onContainer/container", s.onPrimaryContainer, s.primaryContainer))
    add(Triple("onContainer/containerAlt", s.onPrimaryContainer, c.containerAlt))
    add(Triple("onContainerAlt/containerAlt", c.onContainerAlt, c.containerAlt))
    add(Triple("onAlert/alert", c.onAlert, c.alert))
    add(Triple("onWarning/warning", c.onWarning, c.warning))
    add(Triple("onSuccess/success", c.onSuccess, c.success))
    add(Triple("ink/codeBg", s.onSurface, c.codeBg))
    add(Triple("surface/ink", s.surface, s.onSurface))
  }

  @Test
  fun light_allPairsReach4_5() =
    check("light", pairs(lightDevCaptionColors(), lightDevCaptionScheme()))

  @Test
  fun dark_allPairsReach4_5() = check("dark", pairs(darkDevCaptionColors(), darkDevCaptionScheme()))

  // The status-bar icons follow the theme (dark icons in light mode, light icons in dark mode)
  // and sit on the top of the gradient, now that the top bar is transparent.
  @Test
  fun statusBarIcons_reachThreeToOneOnTheGradientTop() {
    assertTrue(ratio(Color.Black, lightDevCaptionColors().bgTop) >= 3.0, "light icons")
    assertTrue(ratio(Color.White, darkDevCaptionColors().bgTop) >= 3.0, "dark icons")
  }
}
