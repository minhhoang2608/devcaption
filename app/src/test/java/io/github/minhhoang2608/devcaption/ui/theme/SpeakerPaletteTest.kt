package io.github.minhhoang2608.devcaption.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class SpeakerPaletteTest {
  @Test
  fun lightPalette_matchesTokens() {
    assertEquals(
      listOf(0xFF1D5BD6, 0xFF0A6B66, 0xFF8A3FA8, 0xFFA3470B, 0xFFB3265E, 0xFF3F6B1D).map {
        Color(it)
      },
      LightSpeakerPalette,
    )
  }

  @Test
  fun darkPalette_matchesDecision() {
    assertEquals(
      listOf(0xFF8FC0FF, 0xFF6FD8CF, 0xFFE3B0F5, 0xFFFFB77A, 0xFFFF9DBB, 0xFFB5DB8B).map {
        Color(it)
      },
      DarkSpeakerPalette,
    )
  }
}
