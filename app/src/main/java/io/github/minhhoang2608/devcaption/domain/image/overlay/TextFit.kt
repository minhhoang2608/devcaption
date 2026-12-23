package io.github.minhhoang2608.devcaption.domain.image.overlay

/** Measures the height in px that [text] needs at [sizeSp] when wrapped to [maxWidthPx]. */
fun interface TextMeasure {
  fun height(text: String, sizeSp: Float, maxWidthPx: Int): Int
}

data class FitResult(val sizeSp: Float, val text: String, val truncated: Boolean)

/** Shrinks text to fit a box, never below [minSp]; truncates with an ellipsis as a last resort. */
object TextFit {
  private const val ELLIPSIS = "…"

  fun fit(
    text: String,
    boxW: Int,
    boxH: Int,
    measure: TextMeasure,
    maxSp: Float = 16f,
    minSp: Float = 10f,
    stepSp: Float = 0.5f,
  ): FitResult {
    fun fits(s: String, sp: Float) = measure.height(s, sp, boxW) <= boxH
    var sp = maxSp
    while (sp >= minSp) {
      if (fits(text, sp)) return FitResult(sp, text, false)
      sp -= stepSp
    }
    // Longest prefix that fits at minSp, with an ellipsis.
    var lo = 0
    var hi = text.length
    while (lo < hi) {
      val mid = (lo + hi + 1) / 2
      if (fits(text.substring(0, mid).trimEnd() + ELLIPSIS, minSp)) lo = mid else hi = mid - 1
    }
    var cut = text.substring(0, lo)
    val space = cut.lastIndexOf(' ')
    if (lo < text.length && !text[lo].isWhitespace() && space > 0) cut = cut.substring(0, space)
    return FitResult(minSp, cut.trimEnd() + ELLIPSIS, true)
  }

  /**
   * True when [result] is not cut, or when what stays still shows at least the first word of [text]
   * (so a cover never shows "…" alone).
   */
  fun showsFirstWord(result: FitResult, text: String): Boolean {
    if (!result.truncated) return true
    val shown = result.text.removeSuffix(ELLIPSIS).trimEnd()
    val firstWord = text.trimStart().takeWhile { !it.isWhitespace() }
    return shown.any { it.isLetterOrDigit() } && shown.startsWith(firstWord)
  }
}
