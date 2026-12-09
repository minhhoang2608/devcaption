package io.github.minhhoang2608.devcaption.domain

/** A glossary term found in a shown text: [start] inclusive, [end] exclusive (UTF-16 indices). */
data class TermSpan(val start: Int, val end: Int, val term: GlossaryEntry)

/** Computes highlight spans for glossary terms in a translation result. Pure Kotlin. */
object GlossaryHighlighter {
  /**
   * Spans of glossary [entries] in [resultText]: case-insensitive, whole word, longest wins, and
   * never inside protected segments (code, URLs, commands...). Offsets index [resultText] directly.
   */
  fun spans(resultText: String, entries: List<GlossaryEntry>): List<TermSpan> {
    if (resultText.isEmpty() || entries.isEmpty()) return emptyList()
    val protected = ProtectedSegments.protectedRanges(resultText)
    val shielded = if (protected.isEmpty()) resultText else shield(resultText, protected)
    return GlossaryApplier.occurrences(shielded, entries)
      .filter { m -> protected.none { m.start <= it.last && it.first < m.end } }
      .map { TermSpan(it.start, it.end, it.entry) }
  }

  /** Overwrites each protected range with `⟦…⟧` of the same length, so offsets stay the same. */
  private fun shield(text: String, ranges: List<IntRange>): String {
    val sb = StringBuilder(text)
    for (r in ranges) {
      val len = r.last - r.first + 1
      if (len == 1) {
        sb.setCharAt(r.first, ' ')
      } else {
        for (k in r) sb.setCharAt(k, '.')
        sb.setCharAt(r.first, '⟦')
        sb.setCharAt(r.last, '⟧')
      }
    }
    return sb.toString()
  }
}
