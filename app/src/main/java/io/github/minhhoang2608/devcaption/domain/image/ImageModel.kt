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

/** Which side of a chat a message sits on. */
enum class MessageSide {
  LEFT,
  RIGHT,
}

/** Chat message details: [sender] is the display name, the lines hold where it was read. */
data class MessageInfo(
  val side: MessageSide,
  val sender: String,
  val senderLine: RecognizedLine? = null,
  val timeLine: RecognizedLine? = null,
)

/** Position of a table cell. */
data class TableCell(val table: Int, val row: Int, val col: Int)

/** Lines that belong together, with their [translation] once known. */
data class ImageBlock(
  val lines: List<RecognizedLine>,
  val type: BlockType = BlockType.PARAGRAPH,
  val translation: String? = null,
  /** Heading level 1-3, only for [BlockType.HEADING]. */
  val level: Int? = null,
  /** List marker such as "•" or "1.", only for [BlockType.LIST_ITEM]. */
  val marker: String? = null,
  val message: MessageInfo? = null,
  val cell: TableCell? = null,
) {
  /** Code is never sent to a translation engine. */
  val translatable: Boolean
    get() = type != BlockType.CODE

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
  /** Why the AI layout failed, one entry per failed call; empty when it worked or was not tried. */
  val layoutFailures: List<LayoutAttempt> = emptyList(),
) {
  /** Translations in reading order (source text where a block has none), for "Sao chép". */
  fun plainText(): String = blocks.joinToString("\n") { it.translation ?: it.text }

  /** Like [plainText], but messages carry their sender ("Lan: …") and code stays as read. */
  fun copyText(): String =
    blocks.joinToString("\n") { block ->
      val body = block.translation ?: block.text
      when {
        block.type == BlockType.CODE -> block.text
        block.type == BlockType.MESSAGE && block.message != null -> "${block.message.sender}: $body"
        else -> body
      }
    }
}
