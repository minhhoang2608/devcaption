package io.github.minhhoang2608.devcaption.ui.theme

import androidx.compose.ui.geometry.Size
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BackgroundGradientTest {
  @Test
  fun angle165_onSquare() {
    val (start, end) = cssGradientLine(165f, Size(100f, 100f))
    // 165° points down and slightly right; the line is symmetric around the centre.
    assertEquals(50f, (start.x + end.x) / 2f, 0.001f)
    assertEquals(50f, (start.y + end.y) / 2f, 0.001f)
    assert(end.y > start.y)
    assert(end.x > start.x)
    // Length per CSS: |w sin a| + |h cos a| = 100 * (0.2588 + 0.9659)
    val dx = end.x - start.x
    val dy = end.y - start.y
    assertEquals(122.47f, Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat(), 0.05f)
  }

  @Test
  fun angle180_isVertical() {
    val (start, end) = cssGradientLine(180f, Size(200f, 400f))
    assertEquals(100f, start.x, 0.001f)
    assertEquals(0f, start.y, 0.001f)
    assertEquals(400f, end.y, 0.001f)
  }
}
