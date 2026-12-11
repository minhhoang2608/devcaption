package io.github.minhhoang2608.devcaption.domain

/** One piece of a speech-engine final: [ended] is true when it closes a sentence. */
data class SentencePiece(val text: String, val ended: Boolean)

/**
 * Splits speech text at sentence ends: `.`, `?`, `!` or `…` (repeated is fine), optionally followed
 * by a closing quote or bracket, and then whitespace or the end of the text. A dot inside a token
 * (`3.5`, `file.kt`) is not a sentence end. Text after the last sentence end is an open piece.
 */
object SentenceSplitter {
  private val END = Regex("[.?!…]+[\"'”’)\\]]*(?=\\s|$)")

  fun split(text: String): List<SentencePiece> {
    val out = ArrayList<SentencePiece>()
    var start = 0
    for (m in END.findAll(text)) {
      val piece = text.substring(start, m.range.last + 1).trim()
      start = m.range.last + 1
      if (piece.isNotEmpty() && piece.any { it.isLetterOrDigit() }) {
        out += SentencePiece(piece, ended = true)
      } else if (piece.isNotEmpty() && out.isNotEmpty()) {
        // Stray punctuation such as a lone "?" still closes the previous piece.
        val last = out.removeAt(out.size - 1)
        out += last.copy(text = last.text + piece)
      } else if (piece.isNotEmpty()) {
        out += SentencePiece(piece, ended = true)
      }
    }
    val tail = text.substring(start).trim()
    if (tail.isNotEmpty()) out += SentencePiece(tail, ended = false)
    return out
  }
}
