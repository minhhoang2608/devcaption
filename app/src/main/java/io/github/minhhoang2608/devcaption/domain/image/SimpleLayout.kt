package io.github.minhhoang2608.devcaption.domain.image

import io.github.minhhoang2608.devcaption.domain.ProtectedSegments
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * The "Bố cục đơn giản" layout: arranges recognised lines into blocks by position only, with no
 * network or model. Pure Kotlin. A chat screenshot becomes message blocks ([ChatLayout]); anything
 * else is grouped into paragraphs and code.
 */
object SimpleLayout {
  /** A gap smaller than this share of the median line height keeps lines in one paragraph. */
  private const val GAP_FACTOR = 0.8

  /** Left edges may differ by this share of the widest line (or one median height, if larger). */
  internal const val ALIGN_WIDTH_SHARE = 0.02

  /**
   * Lines whose vertical centres differ by less than this share of the smaller height share a row.
   */
  private const val SAME_ROW_FACTOR = 0.5

  /**
   * Orders [lines] top to bottom, left to right (renumbering `index` from 1) and groups them into
   * blocks. A line made only of protected text (code, command, URL, identifier) is its own
   * [BlockType.CODE] block with its text untouched.
   */
  fun build(lines: List<RecognizedLine>): List<ImageBlock> {
    val ordered = order(lines.filter { it.text.isNotBlank() })
    if (ordered.isEmpty()) return emptyList()
    val numbered = ordered.mapIndexed { i, l -> l.copy(index = i + 1) }
    return ChatLayout.build(numbered, ChatDetector.detect(numbered))
      ?: paragraphs(numbered, Stats.of(numbered))
  }

  /** Line-height and alignment numbers of a whole image, shared by every paragraph run. */
  internal class Stats(val medianHeight: Int, val tolerance: Double) {
    companion object {
      fun of(numbered: List<RecognizedLine>) =
        Stats(
          median(numbered.map { it.box.height }),
          max(
            median(numbered.map { it.box.height }).toDouble(),
            ALIGN_WIDTH_SHARE * numbered.maxOf { it.box.width },
          ),
        )
    }
  }

  /** Groups [numbered] lines (reading order) into paragraph and code blocks. */
  internal fun paragraphs(numbered: List<RecognizedLine>, stats: Stats): List<ImageBlock> {
    val medianHeight = stats.medianHeight
    val tolerance = stats.tolerance

    val blocks = mutableListOf<ImageBlock>()
    var open = mutableListOf<RecognizedLine>()
    var openIsCode = false

    fun close() {
      if (open.isNotEmpty()) {
        blocks += ImageBlock(open, if (openIsCode) BlockType.CODE else BlockType.PARAGRAPH)
      }
      open = mutableListOf()
    }

    for (cur in numbered) {
      val code = isCode(cur.text)
      val prev = open.lastOrNull()
      val joins =
        prev != null &&
          !code &&
          !openIsCode &&
          cur.box.top - prev.box.bottom < GAP_FACTOR * medianHeight &&
          abs(cur.box.left - prev.box.left) <= tolerance &&
          !sameRow(prev.box, cur.box)
      if (!joins) {
        close()
        openIsCode = code
      }
      open += cur
    }
    close()
    return blocks
  }

  internal fun isCode(text: String): Boolean {
    val ranges = ProtectedSegments.protectedRanges(text)
    if (ranges.isEmpty()) return false
    return text.indices.all { i -> text[i].isWhitespace() || ranges.any { i in it } }
  }

  private fun sameRow(a: TextBox, b: TextBox): Boolean = sameRowCentres(a, b)

  internal fun sameRowCentres(a: TextBox, b: TextBox): Boolean {
    val centreDiff = abs((a.top + a.bottom) - (b.top + b.bottom)) / 2.0
    return centreDiff < SAME_ROW_FACTOR * max(1, min(a.height, b.height))
  }

  /** Sorts into rows (top to bottom), then left to right inside a row. */
  private fun order(lines: List<RecognizedLine>): List<RecognizedLine> {
    val rows = mutableListOf<MutableList<RecognizedLine>>()
    for (l in lines.sortedWith(compareBy({ it.box.top }, { it.box.left }))) {
      val row = rows.firstOrNull { r -> sameRowCentres(r.first().box, l.box) }
      if (row != null) row += l else rows += mutableListOf(l)
    }
    return rows.flatMap { r -> r.sortedBy { it.box.left } }
  }

  internal fun median(values: List<Int>): Int {
    val s = values.sorted()
    return max(1, s[s.size / 2])
  }
}
