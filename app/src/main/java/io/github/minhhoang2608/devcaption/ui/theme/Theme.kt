package io.github.minhhoang2608.devcaption.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

fun lightDevCaptionScheme(): ColorScheme =
  lightColorScheme(
    primary = LightPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    background = Color.White,
    surface = Color.White,
    onBackground = LightInk,
    onSurface = LightInk,
    onSurfaceVariant = LightMuted,
    surfaceVariant = LightSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightDivider,
  )

fun darkDevCaptionScheme(): ColorScheme =
  darkColorScheme(
    primary = DarkPrimary,
    primaryContainer = DarkPrimaryContainer,
    background = DarkBackground,
    surface = DarkSurface,
    onBackground = DarkOnSurface,
    onSurface = DarkOnSurface,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
  )

/** Design tokens the Material scheme has no slot for (term highlight). */
data class DevCaptionColors(
  val termBg: Color,
  val termFg: Color,
  val resultBg: Color = LightResultBg,
  val resultOutline: Color = LightResultOutline,
  val speakers: List<Color> = LightSpeakerPalette,
)

val LocalDevCaptionColors = staticCompositionLocalOf { DevCaptionColors(LightTermBg, LightTermFg) }

/** Follows the system light/dark setting. No dynamic colour: it would override the tokens. */
@Composable
fun DevCaptionTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
  val extra =
    if (darkTheme)
      DevCaptionColors(
        DarkTermBg,
        DarkTermFg,
        DarkPrimaryContainer,
        DarkOutline,
        DarkSpeakerPalette,
      )
    else DevCaptionColors(LightTermBg, LightTermFg)
  CompositionLocalProvider(LocalDevCaptionColors provides extra) {
    MaterialTheme(
      colorScheme = if (darkTheme) darkDevCaptionScheme() else lightDevCaptionScheme(),
      typography = DevCaptionTypography,
      content = content,
    )
  }
}
