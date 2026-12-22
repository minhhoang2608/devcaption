package io.github.minhhoang2608.devcaption.ui.image

import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.domain.image.overlay.FitResult
import io.github.minhhoang2608.devcaption.domain.image.overlay.OverlayEntry
import io.github.minhhoang2608.devcaption.domain.image.overlay.TextFit
import io.github.minhhoang2608.devcaption.domain.image.overlay.TextMeasure

/**
 * Fits the translation into the box as it appears on screen ([k] = view width / image width), so
 * the 10sp floor holds for the size the user actually sees.
 */
fun screenFit(entry: OverlayEntry, k: Float, measure: TextMeasure): FitResult =
  TextFit.fit(
    entry.translation,
    (entry.box.width * k).toInt().coerceAtLeast(1),
    (entry.box.height * k).toInt().coerceAtLeast(1),
    measure,
  )

/** The one style used both to measure and to draw a piece, so measuring equals drawing. */
fun pieceTextStyle(sizeSp: Float): TextStyle =
  TextStyle(fontSize = sizeSp.sp, lineHeight = (sizeSp * 1.2f).sp)

fun composeTextMeasure(measurer: TextMeasurer): TextMeasure = TextMeasure { text, sizeSp, maxW ->
  measurer
    .measure(text, pieceTextStyle(sizeSp), constraints = Constraints(maxWidth = maxW))
    .size
    .height
}
