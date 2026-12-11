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
    onPrimary = Color.White,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightPrimary,
    onSecondary = Color.White,
    secondaryContainer = LightPrimaryContainer,
    onSecondaryContainer = LightOnPrimaryContainer,
    tertiary = LightPrimary,
    onTertiary = Color.White,
    tertiaryContainer = LightPrimaryContainer,
    onTertiaryContainer = LightOnPrimaryContainer,
    background = Color.White,
    surface = Color.White,
    onBackground = LightInk,
    onSurface = LightInk,
    onSurfaceVariant = LightMuted,
    surfaceVariant = LightSurfaceVariant,
    surfaceTint = LightPrimary,
    inverseSurface = LightInk,
    inverseOnSurface = Color.White,
    inversePrimary = DarkPrimary,
    outline = LightOutline,
    outlineVariant = LightDivider,
    surfaceBright = Color.White,
    surfaceDim = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color.White,
  )

fun darkDevCaptionScheme(): ColorScheme =
  darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkBackground,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkPrimary,
    secondary = DarkPrimary,
    onSecondary = DarkBackground,
    secondaryContainer = DarkPrimaryContainer,
    onSecondaryContainer = DarkPrimary,
    tertiary = DarkPrimary,
    onTertiary = DarkBackground,
    tertiaryContainer = DarkPrimaryContainer,
    onTertiaryContainer = DarkPrimary,
    background = DarkBackground,
    surface = DarkSurface,
    onBackground = DarkOnSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurface,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceTint = DarkPrimary,
    inverseSurface = DarkOnSurface,
    inverseOnSurface = DarkBackground,
    inversePrimary = LightPrimary,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
    surfaceBright = DarkSurface,
    surfaceDim = DarkSurface,
    surfaceContainerLowest = DarkSurface,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurface,
    surfaceContainerHighest = DarkSurface,
  )

/** Design tokens the Material scheme has no slot for (term highlight, inline code). */
data class DevCaptionColors(
  val termBg: Color,
  val termFg: Color,
  val resultBg: Color = LightResultBg,
  val resultOutline: Color = LightResultOutline,
  val speakers: List<Color> = LightSpeakerPalette,
  val rowDivider: Color = LightRowDivider,
  val codeBg: Color = LightCodeBg,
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
        DarkOutline,
        DarkCodeBg,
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
