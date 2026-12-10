package io.github.minhhoang2608.devcaption.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Assertions.assertEquals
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
}
