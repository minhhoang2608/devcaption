package io.github.minhhoang2608.devcaption.domain.image.overlay

import io.github.minhhoang2608.devcaption.domain.image.TextBox

/**
 * One piece as it will be drawn. [rect] is in image px. When [covered] is false nothing is drawn
 * over the picture: the piece is only a tap target on the original box and [fit] is null.
 */
data class PlacedPiece(
  val entry: OverlayEntry,
  val rect: TextBox,
  val fit: FitResult?,
  val covered: Boolean,
)

/** Decides, for the on-screen scale k, which pieces get a cover and how big it is. */
object OverlayLayout {
  private const val GAP = 2

  fun place(plan: OverlayPlan, k: Float, measure: TextMeasure): List<PlacedPiece> {
    val placed = ArrayList<TextBox>()
    val result = ArrayList<PlacedPiece>()
    val iw = if (plan.width > 0) plan.width else plan.entries.maxOfOrNull { it.coverBox.right } ?: 0
    val ih =
      if (plan.height > 0) plan.height else plan.entries.maxOfOrNull { it.coverBox.bottom } ?: 0

    fun fitIn(e: OverlayEntry, r: TextBox): FitResult? {
      val f =
        TextFit.fit(
          e.translation,
          (r.width * k).toInt().coerceAtLeast(1),
          (r.height * k).toInt().coerceAtLeast(1),
          measure,
        )
      return f.takeIf { TextFit.showsFirstWord(it, e.translation) }
    }

    for (e in plan.entries) {
      if (e.unchanged) {
        result += PlacedPiece(e, e.box, null, false)
        continue
      }
      // Glyph boxes plus the covers other blocks have or will have: a cover never touches either.
      val otherCovers = plan.entries.filter { it !== e && !it.unchanged }.map { it.coverBox }
      val obstacles =
        plan.obstacles.toMutableList().also { it.remove(e.box) } + otherCovers + placed
      // Prefer a full translation: grow right, down, up before settling for a cut one.
      var rect = clip(e.coverBox, e.box, otherCovers + placed)
      var fit = fitIn(e, rect)?.takeIf { !it.truncated }
      if (fit == null) {
        for (step in 0..2) {
          rect = grow(rect, step, obstacles, iw, ih)
          fit = fitIn(e, rect)?.takeIf { !it.truncated }
          if (fit != null) break
        }
      }
      if (fit == null) fit = fitIn(e, rect)
      if (fit == null) {
        result += PlacedPiece(e, e.box, null, false)
      } else {
        placed += rect
        result += PlacedPiece(e, rect, fit, true)
      }
    }
    return result
  }

  /** Cuts [r] back (never past [keep]) so it no longer overlaps any of [others]. */
  private fun clip(r: TextBox, keep: TextBox, others: List<TextBox>): TextBox {
    var out = r
    for (o in others) {
      if (!(o.left < out.right && o.right > out.left && o.top < out.bottom && o.bottom > out.top)) {
        continue
      }
      val options = ArrayList<TextBox>()
      if (o.right <= keep.left) options += out.copy(left = maxOf(out.left, o.right))
      if (o.left >= keep.right) options += out.copy(right = minOf(out.right, o.left))
      if (o.bottom <= keep.top) options += out.copy(top = maxOf(out.top, o.bottom))
      if (o.top >= keep.bottom) options += out.copy(bottom = minOf(out.bottom, o.top))
      out = options.maxByOrNull { it.width.toLong() * it.height } ?: out
    }
    return out
  }

  /** Step 0 grows right, 1 down, 2 up, each up to the nearest obstacle or the image edge. */
  private fun grow(r: TextBox, step: Int, obstacles: List<TextBox>, iw: Int, ih: Int): TextBox {
    fun overlapsY(o: TextBox) = o.top < r.bottom && o.bottom > r.top
    fun overlapsX(o: TextBox) = o.left < r.right && o.right > r.left
    return when (step) {
      0 -> {
        val edge =
          obstacles.filter { overlapsY(it) && it.left >= r.right }.minOfOrNull { it.left - GAP }
        r.copy(right = maxOf(r.right, minOf(iw, edge ?: iw)))
      }
      1 -> {
        val edge =
          obstacles.filter { overlapsX(it) && it.top >= r.bottom }.minOfOrNull { it.top - GAP }
        r.copy(bottom = maxOf(r.bottom, minOf(ih, edge ?: ih)))
      }
      else -> {
        val edge =
          obstacles.filter { overlapsX(it) && it.bottom <= r.top }.maxOfOrNull { it.bottom + GAP }
        r.copy(top = minOf(r.top, maxOf(0, edge ?: 0)))
      }
    }
  }
}
