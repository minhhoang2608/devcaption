package io.github.minhhoang2608.devcaption.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

fun lightDevCaptionScheme(): ColorScheme =
  lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnGrad,
    primaryContainer = LightContainer,
    onPrimaryContainer = LightOnContainer,
    secondary = LightPrimary,
    onSecondary = LightOnGrad,
    secondaryContainer = LightContainer,
    onSecondaryContainer = LightOnContainer,
    tertiary = LightPrimary,
    onTertiary = LightOnGrad,
    tertiaryContainer = LightContainerAlt,
    onTertiaryContainer = LightOnContainerAlt,
    error = LightOnAlert,
    onError = LightAlert,
    errorContainer = LightAlert,
    onErrorContainer = LightOnAlert,
    background = LightBgMid,
    surface = LightSurface,
    onBackground = LightInk,
    onSurface = LightInk,
    onSurfaceVariant = LightMuted,
    surfaceVariant = LightCodeBg,
    surfaceTint = LightPrimary,
    inverseSurface = LightInk,
    inverseOnSurface = LightSurface,
    inversePrimary = DarkPrimary,
    outline = LightMuted,
    outlineVariant = LightDivider,
    surfaceBright = LightSurface,
    surfaceDim = LightSurface,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurface,
    surfaceContainerHighest = LightSurface,
  )

fun darkDevCaptionScheme(): ColorScheme =
  darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnGrad,
    primaryContainer = DarkContainer,
    onPrimaryContainer = DarkOnContainer,
    secondary = DarkPrimary,
    onSecondary = DarkOnGrad,
    secondaryContainer = DarkContainer,
    onSecondaryContainer = DarkOnContainer,
    tertiary = DarkPrimary,
    onTertiary = DarkOnGrad,
    tertiaryContainer = DarkContainerAlt,
    onTertiaryContainer = DarkOnContainerAlt,
    error = DarkOnAlert,
    onError = DarkAlert,
    errorContainer = DarkAlert,
    onErrorContainer = DarkOnAlert,
    background = DarkBgMid,
    surface = DarkSurface,
    onBackground = DarkInk,
    onSurface = DarkInk,
    surfaceVariant = DarkCodeBg,
    onSurfaceVariant = DarkMuted,
    surfaceTint = DarkPrimary,
    inverseSurface = DarkInk,
    inverseOnSurface = DarkSurface,
    inversePrimary = LightPrimary,
    outline = DarkMuted,
    outlineVariant = DarkDivider,
    surfaceBright = DarkSurface,
    surfaceDim = DarkSurface,
    surfaceContainerLowest = DarkSurface,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurface,
    surfaceContainerHighest = DarkSurface,
  )

/** Design tokens the Material scheme has no slot for. */
data class DevCaptionColors(
  val bgTop: Color,
  val bgMid: Color,
  val bgBottom: Color,
  val gradStart: Color,
  val gradEnd: Color,
  val onGrad: Color,
  val containerAlt: Color,
  val onContainerAlt: Color,
  val alert: Color,
  val onAlert: Color,
  val warning: Color,
  val onWarning: Color,
  val success: Color,
  val onSuccess: Color,
  val divider: Color,
  val codeBg: Color,
  val surface: Color,
  val speakers: List<Color>,
)

fun lightDevCaptionColors() =
  DevCaptionColors(
    bgTop = LightBgTop,
    bgMid = LightBgMid,
    bgBottom = LightBgBottom,
    gradStart = LightGradStart,
    gradEnd = LightGradEnd,
    onGrad = LightOnGrad,
    containerAlt = LightContainerAlt,
    onContainerAlt = LightOnContainerAlt,
    alert = LightAlert,
    onAlert = LightOnAlert,
    warning = LightWarning,
    onWarning = LightOnWarning,
    success = LightSuccess,
    onSuccess = LightOnSuccess,
    divider = LightDivider,
    codeBg = LightCodeBg,
    surface = LightSurface,
    speakers = LightSpeakerPalette,
  )

fun darkDevCaptionColors() =
  DevCaptionColors(
    bgTop = DarkBgTop,
    bgMid = DarkBgMid,
    bgBottom = DarkBgBottom,
    gradStart = DarkGradStart,
    gradEnd = DarkGradEnd,
    onGrad = DarkOnGrad,
    containerAlt = DarkContainerAlt,
    onContainerAlt = DarkOnContainerAlt,
    alert = DarkAlert,
    onAlert = DarkOnAlert,
    warning = DarkWarning,
    onWarning = DarkOnWarning,
    success = DarkSuccess,
    onSuccess = DarkOnSuccess,
    divider = DarkDivider,
    codeBg = DarkCodeBg,
    surface = DarkSurface,
    speakers = DarkSpeakerPalette,
  )

val LocalDevCaptionColors = staticCompositionLocalOf { lightDevCaptionColors() }

/** Shapes from the design: 16dp input, 24dp card and dialog, 28dp sheet. */
val DevCaptionShapes =
  Shapes(
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

/** Buttons, chips, search fields and the tab bar are pills. */
val PillShape = RoundedCornerShape(50)

/**
 * Start and end of a CSS-style linear gradient with [angleDegrees] (0° = to top, 90° = to right,
 * 180° = to bottom) on a box of [size]. The gradient line passes through the centre and is as long
 * as the CSS spec says, so the corners get the first and last stop.
 */
internal fun cssGradientLine(angleDegrees: Float, size: Size): Pair<Offset, Offset> {
  val rad = Math.toRadians(angleDegrees.toDouble())
  val dx = sin(rad).toFloat()
  val dy = -cos(rad).toFloat()
  val half = (abs(size.width * dx) + abs(size.height * dy)) / 2f
  val c = Offset(size.width / 2f, size.height / 2f)
  return Offset(c.x - dx * half, c.y - dy * half) to Offset(c.x + dx * half, c.y + dy * half)
}

/** App background: bg-top → bg-mid → bg-bottom at 165°. */
@Composable
fun Modifier.devCaptionBackground(): Modifier {
  val c = LocalDevCaptionColors.current
  return this.drawBehind {
    val (start, end) = cssGradientLine(165f, size)
    drawRect(
      Brush.linearGradient(
        colorStops = arrayOf(0f to c.bgTop, 0.48f to c.bgMid, 1f to c.bgBottom),
        start = start,
        end = end,
      )
    )
  }
}

/** Follows the system light/dark setting. No dynamic colour: it would override the tokens. */
@Composable
fun DevCaptionTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
  val extra = if (darkTheme) darkDevCaptionColors() else lightDevCaptionColors()
  val scheme = if (darkTheme) darkDevCaptionScheme() else lightDevCaptionScheme()
  CompositionLocalProvider(
    LocalDevCaptionColors provides extra,
    LocalMotion provides rememberSystemMotion(),
  ) {
    MaterialTheme(
      colorScheme = scheme,
      typography = DevCaptionTypography,
      shapes = DevCaptionShapes,
    ) {
      // MaterialTheme does not provide a content colour (default black). The shell Scaffold is
      // transparent, so a Text without a colour would be black on the dark background.
      CompositionLocalProvider(LocalContentColor provides scheme.onSurface, content = content)
    }
  }
}
