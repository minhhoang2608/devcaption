package io.github.minhhoang2608.devcaption.domain

/**
 * One glossary hit in a text: [source] is the text as written, [start] inclusive, [end] exclusive.
 */
data class GlossaryMatch(
  val entry: GlossaryEntry,
  val start: Int,
  val end: Int,
  val source: String,
)

/** A glossary term masked as `⟦G<i>⟧` for the offline engine. */
data class OfflineTerm(val source: String, val replacement: String)

data class OfflineMasked(val masked: String, val terms: List<OfflineTerm>)

/**
 * Pure glossary logic. Matching is case-insensitive and whole word (letters, digits, `_` and `-`
 * are word characters, so `redeploy` and `pre-deploy` do not match `deploy`). The longest term wins
 * and `⟦…⟧` placeholder spans are never matched. Multi-word terms match single spaces only.
 */
object GlossaryApplier {
  private const val OPEN = '⟦'
  private const val CLOSE = '⟧'
  // ML Kit can change the placeholder on the way through (`⟦g0⟧`, `⟦ G0 ⟧`), so restore accepts
  // any case and spacing around the letter and the index.
  private val offlinePlaceholder = Regex("⟦\\s*[Gg]\\s*(\\d+)\\s*⟧")

  /** All occurrences of glossary terms in [text], in text order, without overlaps. */
  fun occurrences(text: String, entries: List<GlossaryEntry>): List<GlossaryMatch> {
    val terms =
      entries
        .filter { it.term.isNotBlank() }
        .distinctBy { it.term.lowercase() }
        .sortedByDescending { it.term.length }
    if (terms.isEmpty() || text.isEmpty()) return emptyList()
    val result = mutableListOf<GlossaryMatch>()
    var i = 0
    while (i < text.length) {
      if (text[i] == OPEN) {
        val close = text.indexOf(CLOSE, i)
        if (close >= 0) {
          i = close + 1
          continue
        }
      }
      val hit =
        terms.firstOrNull { t ->
          val end = i + t.term.length
          end <= text.length &&
            text.regionMatches(i, t.term, 0, t.term.length, ignoreCase = true) &&
            (i == 0 || !isWordChar(text[i - 1])) &&
            (end == text.length || !isWordChar(text[end]))
        }
      if (hit != null) {
        val end = i + hit.term.length
        result += GlossaryMatch(hit, i, end, text.substring(i, end))
        i = end
      } else {
        i++
      }
    }
    return result
  }

  /** Distinct entries found in [text], in order of first appearance. */
  fun match(text: String, entries: List<GlossaryEntry>): List<GlossaryEntry> =
    occurrences(text, entries).map { it.entry }.distinct()

  fun promptLines(text: String, entries: List<GlossaryEntry>): List<String> =
    promptLines(occurrences(text, entries))

  /** One line per distinct term; empty when there are no matches. */
  fun promptLines(matches: List<GlossaryMatch>): List<String> =
    matches
      .map { it.entry }
      .distinct()
      .map { "- ${it.term} → ${if (it.keepEnglish) "giữ nguyên" else it.translation}" }

  fun maskForOffline(text: String, entries: List<GlossaryEntry>): OfflineMasked {
    val found = occurrences(text, entries)
    val sb = StringBuilder()
    var last = 0
    found.forEachIndexed { index, m ->
      sb.append(text, last, m.start).append("⟦G").append(index).append(CLOSE)
      last = m.end
    }
    sb.append(text, last, text.length)
    val terms =
      found.map {
        OfflineTerm(it.source, if (it.entry.keepEnglish) it.source else it.entry.translation)
      }
    return OfflineMasked(sb.toString(), terms)
  }

  /**
   * Puts replacements back, also for placeholders the engine changed in case or spacing; a missing
   * or unknown placeholder is left as is.
   */
  fun restoreAfterOffline(translated: String, terms: List<OfflineTerm>): String =
    offlinePlaceholder.replace(translated) { m ->
      val index = m.groupValues[1].toIntOrNull()
      if (index != null && index < terms.size) terms[index].replacement else m.value
    }

  private fun isWordChar(c: Char) = c.isLetterOrDigit() || c == '_' || c == '-'
}
