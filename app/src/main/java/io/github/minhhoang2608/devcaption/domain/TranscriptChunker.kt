package io.github.minhhoang2608.devcaption.domain

/** Renders a transcript as `Name: text` lines and splits it into parts that fit a token budget. */
object TranscriptChunker {
  const val DEFAULT_TOKEN_BUDGET = 6_000
  private const val CHARS_PER_TOKEN = 4

  fun line(name: String, text: String): String = "$name: ${text.trim()}"

  /**
   * Splits [lines] into parts at line boundaries. A part holds at most [tokenBudget] estimated
   * tokens (chars / 4); one line longer than that is cut into pieces. No lines gives no parts.
   */
  fun split(lines: List<String>, tokenBudget: Int = DEFAULT_TOKEN_BUDGET): List<String> {
    val maxChars = (tokenBudget * CHARS_PER_TOKEN).coerceAtLeast(1)
    val parts = ArrayList<String>()
    val current = StringBuilder()
    fun flush() {
      if (current.isNotEmpty()) parts += current.toString()
      current.clear()
    }
    for (line in lines.filter { it.isNotBlank() }) {
      for (piece in line.chunked(maxChars)) {
        val extra = piece.length + if (current.isEmpty()) 0 else 1
        if (current.isNotEmpty() && current.length + extra > maxChars) flush()
        if (current.isNotEmpty()) current.append('\n')
        current.append(piece)
      }
    }
    flush()
    return parts
  }
}
