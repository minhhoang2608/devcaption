package io.github.minhhoang2608.devcaption.domain

/**
 * Finds and removes Chinese, Japanese or Korean characters a model slipped into a Vietnamese reply.
 */
object CjkGuard {
  private fun isCjk(cp: Int): Boolean =
    when (Character.UnicodeScript.of(cp)) {
      Character.UnicodeScript.HAN,
      Character.UnicodeScript.HIRAGANA,
      Character.UnicodeScript.KATAKANA,
      Character.UnicodeScript.HANGUL -> true
      else -> false
    }

  private fun foreignPoints(reply: String, source: String): List<Int> {
    val known = HashSet<Int>()
    source.codePoints().forEach { known.add(it) }
    return reply.codePoints().toArray().filter { isCjk(it) && it !in known }
  }

  /** True when the reply has a CJK character that the source text does not have. */
  fun foreign(reply: String, source: String): Boolean = foreignPoints(reply, source).isNotEmpty()

  /** Removes those characters and the double spaces left behind. */
  fun strip(reply: String, source: String): String {
    val bad = foreignPoints(reply, source).toSet()
    if (bad.isEmpty()) return reply
    val sb = StringBuilder()
    reply.codePoints().forEach { if (it !in bad) sb.appendCodePoint(it) }
    return sb.toString().lines().joinToString("\n") { line ->
      val indent = line.takeWhile { it == ' ' }
      indent + line.substring(indent.length).replace(Regex(" {2,}"), " ")
    }
  }
}
