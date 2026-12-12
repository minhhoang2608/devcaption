package io.github.minhhoang2608.devcaption.domain

import kotlin.coroutines.cancellation.CancellationException

/**
 * Capitalises a Vietnamese sentence that starts with a kept glossary term ("logs cho thấy…" → "Logs
 * cho thấy…"). Only the first letter of a glossary match is changed, and only when:
 * - the stored term is all lowercase (terms with their own casing such as `iOS` stay as they are),
 * - the match itself starts with a lowercase letter,
 * - the match starts a sentence: the start of the text or of a line (after an optional list
 *   marker), or after `.`, `!`, `?` or `…` followed by whitespace,
 * - the match is outside protected segments (code, commands, URLs, identifiers), which
 *   [GlossaryHighlighter] already guarantees.
 *
 * Everything else, including the string length and all other characters, stays byte for byte.
 */
object SentenceStartCapitalizer {
  fun apply(text: String, entries: List<GlossaryEntry>): String {
    if (text.isEmpty() || entries.isEmpty()) return text
    val starts =
      GlossaryHighlighter.spans(text, entries)
        .filter { isLowercaseTerm(it.term.term) && text[it.start].isLowerCase() }
        .map { it.start }
        .filter { isSentenceStart(text, it) }
    if (starts.isEmpty()) return text
    val sb = StringBuilder(text)
    for (i in starts) {
      val upper = text[i].uppercaseChar()
      // Only a one-to-one change keeps every offset (and protected segment) in place.
      if (upper != text[i] && upper.lowercaseChar() == text[i]) sb.setCharAt(i, upper)
    }
    return sb.toString()
  }

  private fun isLowercaseTerm(term: String): Boolean =
    term.any { it.isLetter() } && term == term.lowercase()

  internal fun isSentenceStart(text: String, index: Int): Boolean {
    var i = index - 1
    var sawSpace = false
    while (i >= 0 && (text[i] == ' ' || text[i] == '\t')) {
      sawSpace = true
      i--
    }
    if (i < 0 || text[i] == '\n' || text[i] == '\r') return true
    if (sawSpace && text[i] in SENTENCE_END) return true
    // A list marker at the start of a line: "- logs …", "* pods …", "• sidecar …".
    if (sawSpace && text[i] in LIST_MARKERS) {
      var j = i - 1
      while (j >= 0 && (text[j] == ' ' || text[j] == '\t')) j--
      return j < 0 || text[j] == '\n' || text[j] == '\r'
    }
    return false
  }

  private val SENTENCE_END = setOf('.', '!', '?', '…')
  private val LIST_MARKERS = setOf('-', '*', '•')
}

/**
 * Applies [SentenceStartCapitalizer] to EN→VI results of [delegate]. A failing glossary read leaves
 * the result unchanged; VI→EN results are never touched.
 */
class SentenceStartTranslateEngine(
  internal val delegate: TranslateEngine,
  private val entries: suspend () -> List<GlossaryEntry>,
) : TranslateEngine {
  override suspend fun translate(text: String, direction: Direction): TranslateResult {
    val result = delegate.translate(text, direction)
    if (direction != Direction.EN_VI) return result
    val list =
      try {
        entries()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        return result
      }
    return result.copy(text = SentenceStartCapitalizer.apply(result.text, list))
  }
}
