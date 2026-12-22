package io.github.minhhoang2608.devcaption.domain.image

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TranslationSource

/** A rectangle in image pixels. Plain Ints so JVM tests need no Android types. */
data class TextBox(val left: Int, val top: Int, val right: Int, val bottom: Int) {
  /** Horizontal size in pixels. */
  val width: Int
    get() = right - left

  /** Vertical size in pixels. */
  val height: Int
    get() = bottom - top
}

/** One line of text found in an image. [index] is the 1-based reading-order number. */
data class RecognizedLine(val index: Int, val text: String, val box: TextBox)

/** What a block of lines is, so a view can draw it fittingly. */
enum class BlockType {
  HEADING,
  PARAGRAPH,
  LIST_ITEM,
  MESSAGE,
  CODE,
  TABLE_CELL,
  UI,
}

/** Lines that belong together, with their [translation] once known. */
data class ImageBlock(
  val lines: List<RecognizedLine>,
  val type: BlockType = BlockType.PARAGRAPH,
  val translation: String? = null,
) {
  /** The source text of the block: its lines joined by a newline. */
  val text: String
    get() = lines.joinToString("\n") { it.text }
}

/** How the blocks were built: by simple rules or by the AI layout step. */
enum class LayoutKind {
  SIMPLE,
  AI,
}

/** The translated image: one model that later views only draw differently. */
data class ImageTranslation(
  val blocks: List<ImageBlock>,
  val layoutKind: LayoutKind = LayoutKind.SIMPLE,
  val source: TranslationSource,
  val direction: Direction,
) {
  /** Translations in reading order (source text where a block has none), for "Sao chép". */
  fun plainText(): String = blocks.joinToString("\n") { it.translation ?: it.text }
}
