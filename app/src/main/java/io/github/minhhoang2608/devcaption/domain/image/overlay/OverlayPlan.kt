package io.github.minhhoang2608.devcaption.domain.image.overlay

import io.github.minhhoang2608.devcaption.domain.image.ImageTranslation
import io.github.minhhoang2608.devcaption.domain.image.TextBox

/**
 * What to draw over one block: where, cover and text colour, fitted text and the full strings.
 * [coverBox] is [box] padded so the glyph edges are hidden, never touching another block's text.
 * [unchanged] means the translation equals the original, so nothing needs covering.
 */
data class OverlayEntry(
  val blockIndex: Int,
  val box: TextBox,
  val coverArgb: Int,
  val textArgb: Int,
  val fit: FitResult,
  val original: String,
  val translation: String,
  val unchanged: Boolean = false,
  val coverBox: TextBox = box,
)

/**
 * Everything an overlay view needs, derived from an existing translation without any engine.
 * [obstacles] are the original boxes of every block (code too), which covers must never hide.
 */
data class OverlayPlan(
  val entries: List<OverlayEntry>,
  val width: Int = 0,
  val height: Int = 0,
  val obstacles: List<TextBox> = emptyList(),
) {
  companion object {
    fun build(
      translation: ImageTranslation,
      pixels: PixelSource,
      measure: TextMeasure,
    ): OverlayPlan {
      val boxes =
        translation.blocks.map { block ->
          if (block.lines.isEmpty()) null
          else
            TextBox(
              block.lines.minOf { it.box.left },
              block.lines.minOf { it.box.top },
              block.lines.maxOf { it.box.right },
              block.lines.maxOf { it.box.bottom },
            )
        }
      val entries =
        translation.blocks.mapIndexedNotNull { index, block ->
          val box = boxes[index] ?: return@mapIndexedNotNull null
          if (!block.translatable) return@mapIndexedNotNull null
          val heights = block.lines.map { it.box.height }.sorted()
          val pad = maxOf(2, heights[heights.size / 2] / 5)
          val others = boxes.filterIndexed { i, b -> i != index && b != null }.filterNotNull()
          val coverBox = padded(box, pad, pixels.width, pixels.height, others)
          val cover = CoverColor.sample(pixels, coverBox)
          val shown = block.translation ?: block.text
          OverlayEntry(
            blockIndex = index,
            box = box,
            coverArgb = cover,
            textArgb = ContrastColor.pick(cover),
            fit = TextFit.fit(shown, box.width, box.height, measure),
            original = block.text,
            translation = shown,
            unchanged = shown.trim() == block.text.trim(),
            coverBox = coverBox,
          )
        }
      return OverlayPlan(entries, pixels.width, pixels.height, boxes.filterNotNull())
    }

    /**
     * [box] grown by [pad], clamped to the image and cut back wherever it would reach another box.
     */
    private fun padded(box: TextBox, pad: Int, w: Int, h: Int, others: List<TextBox>): TextBox {
      var l = maxOf(0, box.left - pad)
      var t = maxOf(0, box.top - pad)
      var r = minOf(w, box.right + pad)
      var b = minOf(h, box.bottom + pad)
      for (o in others) {
        if (o.left >= r || o.right <= l || o.top >= b || o.bottom <= t) continue
        when {
          o.top >= box.bottom -> b = minOf(b, o.top)
          o.bottom <= box.top -> t = maxOf(t, o.bottom)
          o.left >= box.right -> r = minOf(r, o.left)
          o.right <= box.left -> l = maxOf(l, o.right)
        }
      }
      return TextBox(
        minOf(l, box.left),
        minOf(t, box.top),
        maxOf(r, box.right),
        maxOf(b, box.bottom),
      )
    }
  }
}
