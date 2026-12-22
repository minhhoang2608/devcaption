package io.github.minhhoang2608.devcaption.ui.image

import io.github.minhhoang2608.devcaption.domain.image.TextBox
import io.github.minhhoang2608.devcaption.domain.image.overlay.FitResult
import io.github.minhhoang2608.devcaption.domain.image.overlay.OverlayEntry
import io.github.minhhoang2608.devcaption.domain.image.overlay.TextMeasure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenFitTest {
  // 8 px per character at any size, 20 px per line.
  private val measure = TextMeasure { text, _, w ->
    val perLine = (w / 8).coerceAtLeast(1)
    ((text.length + perLine - 1) / perLine).coerceAtLeast(1) * 20
  }

  private fun entry(text: String, box: TextBox) =
    OverlayEntry(0, box, 0, 0, FitResult(10f, text, false), text, text)

  @Test
  fun largeImageShownSmallKeepsTheFloor() {
    val e = entry("Phiên làm việc đã hết hạn", TextBox(0, 0, 4000, 400))
    val fit = screenFit(e, 0.25f, measure)
    assertTrue(fit.sizeSp >= 10f)
    assertEquals(e.translation, fit.text)
  }

  @Test
  fun fullWidthScreenshotKeepsTheFloor() {
    val e = entry("Đăng nhập lại để tiếp tục", TextBox(40, 40, 1000, 100))
    assertTrue(screenFit(e, 1000f / 1080f, measure).sizeSp >= 10f)
  }

  @Test
  fun longTextInTinyScreenBoxIsEllipsizedAtFloor() {
    val text = "Phiên làm việc đã hết hạn, hãy đăng nhập lại để tiếp tục công việc"
    val e = entry(text, TextBox(0, 0, 400, 100))
    val fit = screenFit(e, 0.25f, measure)
    assertEquals(10f, fit.sizeSp, 0f)
    assertTrue(fit.truncated)
    assertTrue(fit.text.endsWith("…"))
    assertTrue(text.startsWith(fit.text.removeSuffix("…")))
  }

  @Test
  fun shortTextInBigBoxUsesMax() {
    val fit = screenFit(entry("OK", TextBox(0, 0, 500, 300)), 1f, measure)
    assertEquals(16f, fit.sizeSp, 0f)
    assertFalse(fit.truncated)
  }
}
