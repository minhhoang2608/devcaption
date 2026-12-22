package io.github.minhhoang2608.devcaption.domain.image.overlay

import io.github.minhhoang2608.devcaption.domain.image.ImageTranslation
import io.github.minhhoang2608.devcaption.domain.image.TextBox

/** What to draw over one block: where, cover and text colour, fitted text and the full strings. */
data class OverlayEntry(
  val blockIndex: Int,
  val box: TextBox,
  val coverArgb: Int,
  val textArgb: Int,
  val fit: FitResult,
  val original: String,
  val translation: String,
)

/** Everything an overlay view needs, derived from an existing translation without any engine. */
data class OverlayPlan(val entries: List<OverlayEntry>) {
  companion object {
    fun build(
      translation: ImageTranslation,
      pixels: PixelSource,
      measure: TextMeasure,
    ): OverlayPlan {
      val entries =
        translation.blocks.mapIndexedNotNull { index, block ->
          if (!block.translatable || block.lines.isEmpty()) return@mapIndexedNotNull null
          val box =
            TextBox(
              block.lines.minOf { it.box.left },
              block.lines.minOf { it.box.top },
              block.lines.maxOf { it.box.right },
              block.lines.maxOf { it.box.bottom },
            )
          val cover = CoverColor.sample(pixels, box)
          val shown = block.translation ?: block.text
          OverlayEntry(
            blockIndex = index,
            box = box,
            coverArgb = cover,
            textArgb = ContrastColor.pick(cover),
            fit = TextFit.fit(shown, box.width, box.height, measure),
            original = block.text,
            translation = shown,
          )
        }
      return OverlayPlan(entries)
    }
  }
}
