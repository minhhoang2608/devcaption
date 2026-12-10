package io.github.minhhoang2608.devcaption.ui.theme

import androidx.compose.ui.graphics.Color
import io.github.minhhoang2608.devcaption.domain.SpeakerLabels

val LightSpeakerPalette: List<Color> =
  listOf(
    Color(0xFF007A4E),
    Color(0xFFB0204A),
    Color(0xFF1565C0),
    Color(0xFF8E24AA),
    Color(0xFFEF6C00),
    Color(0xFF00838F),
  )

val DarkSpeakerPalette: List<Color> =
  listOf(
    Color(0xFF3FD69B),
    Color(0xFFFF8FAB),
    Color(0xFF90CAF9),
    Color(0xFFCE93D8),
    Color(0xFFFFB74D),
    Color(0xFF4DD0E1),
  )

fun speakerColor(index: Int, dark: Boolean): Color =
  (if (dark) DarkSpeakerPalette else LightSpeakerPalette)[SpeakerLabels.paletteSlot(index)]
