package io.github.minhhoang2608.devcaption.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class SpeakerPaletteTest {
  @Test
  fun lightPalette_matchesTokens() {
    assertEquals(
      listOf(0xFF007A4E, 0xFFB0204A, 0xFF1565C0, 0xFF8E24AA, 0xFFEF6C00, 0xFF00838F).map {
        Color(it)
      },
      LightSpeakerPalette,
    )
  }

  @Test
  fun darkPalette_matchesDecision() {
    assertEquals(
      listOf(0xFF3FD69B, 0xFFFF8FAB, 0xFF90CAF9, 0xFFCE93D8, 0xFFFFB74D, 0xFF4DD0E1).map {
        Color(it)
      },
      DarkSpeakerPalette,
    )
  }

  @Test
  fun speakerColor_wraps() {
    assertEquals(LightSpeakerPalette[1], speakerColor(7, dark = false))
    assertEquals(DarkSpeakerPalette[2], speakerColor(2, dark = true))
  }
}
