package io.github.minhhoang2608.devcaption.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R

/**
 * Headings use the bundled Be Vietnam Pro (res/font, local files only). Body and labels use the
 * system sans-serif (Roboto on Android), code uses monospace (docs/design/README.md, section Chữ).
 */
val HeadingFontFamily: FontFamily =
  FontFamily(
    Font(R.font.be_vietnam_pro_semibold, FontWeight.SemiBold),
    Font(R.font.be_vietnam_pro_bold, FontWeight.Bold),
  )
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
