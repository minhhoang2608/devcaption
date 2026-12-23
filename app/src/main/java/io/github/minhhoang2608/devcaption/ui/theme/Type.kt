package io.github.minhhoang2608.devcaption.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Be Vietnam Pro 700 is intended for headings and Roboto 400/500 for body and labels
 * (docs/design/README.md, section Chữ). Until the font files are bundled by a follow-up chore, both
 * use the system sans-serif (Roboto on Android, full Vietnamese glyphs). Only these two values
 * change when the files arrive.
 */
val HeadingFontFamily: FontFamily = FontFamily.SansSerif
val BodyFontFamily: FontFamily = FontFamily.SansSerif
val CodeFontFamily: FontFamily = FontFamily.Monospace

/** No text style in the theme is smaller than this. */
const val MIN_TEXT_SP = 12

private const val BODY_LINE_HEIGHT_RATIO = 1.45f

private fun heading(size: Int, line: Float = 1.25f) =
  TextStyle(
    fontFamily = HeadingFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = size.sp,
    lineHeight = (size * line).sp,
  )

private fun body(size: Int, weight: FontWeight, lineHeight: TextUnit) =
  TextStyle(
    fontFamily = BodyFontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight,
  )

val CodeTextStyle =
  TextStyle(fontFamily = CodeFontFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp)

internal val DevCaptionTypography =
  Typography(
    displayLarge = heading(40),
    displayMedium = heading(36),
    displaySmall = heading(32),
    headlineLarge = heading(30),
    headlineMedium = heading(28),
    headlineSmall = heading(26),
    titleLarge = heading(20),
    titleMedium = heading(17),
    titleSmall = heading(15),
    bodyLarge = body(15, FontWeight.W500, (15 * BODY_LINE_HEIGHT_RATIO).sp),
    bodyMedium = body(15, FontWeight.W400, (15 * BODY_LINE_HEIGHT_RATIO).sp),
    bodySmall = body(13, FontWeight.W400, (13 * BODY_LINE_HEIGHT_RATIO).sp),
    labelLarge = body(14, FontWeight.W500, 20.sp),
    labelMedium = body(13, FontWeight.W500, 18.sp),
    labelSmall = body(MIN_TEXT_SP, FontWeight.W500, 16.sp),
  )
