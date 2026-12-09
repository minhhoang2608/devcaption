package io.github.minhhoang2608.devcaption.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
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

/** Follows the system light/dark setting. No dynamic colour: it would override the tokens. */
@Composable
fun DevCaptionTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = if (darkTheme) darkDevCaptionScheme() else lightDevCaptionScheme(),
    typography = DevCaptionTypography,
    content = content,
  )
}
