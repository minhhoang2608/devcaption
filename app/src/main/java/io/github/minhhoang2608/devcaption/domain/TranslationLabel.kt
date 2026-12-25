package io.github.minhhoang2608.devcaption.domain

/**
 * Removes a label such as "**Bản dịch:**" that a model puts before its translation. Only the very
 * start of the reply is looked at; the rest stays byte for byte. A label the source itself starts
 * with is kept (an English "Translation:" legitimately becomes "Bản dịch:").
 */
object TranslationLabel {
  private val NAMES = listOf("Bản dịch", "Dịch", "Tiếng Việt", "Translation")
  private const val MARK = "(?:\\*\\*|__)"
  private val NAME_PART = NAMES.joinToString("|") { Regex.escape(it) }
  private const val HEAD = "^\\s*(?:$MARK\\s*(?:NAME)\\s*(?::\\s*$MARK|$MARK\\s*:)|(?:NAME)\\s*:)"
  private val HEAD_RE = HEAD.replace("NAME", NAME_PART)
  private val FULL = Regex("$HEAD_RE[ \\t]*(?:\\r?\\n)*[ \\t]*", RegexOption.IGNORE_CASE)
  private val START = Regex(HEAD_RE, RegexOption.IGNORE_CASE)

  /** Possible starts of a label, lower case, without the leading marks and spaces. */
  private val PREFIXES: List<String> = NAMES.map { it.lowercase() }

  fun strip(source: String, reply: String): String {
    if (START.containsMatchIn(source)) return reply
    return reply.replaceFirst(FULL, "")
  }

  /** Same for a streamed prefix; returns "" while [partial] may still turn into a label. */
  fun stripPartial(source: String, partial: String): String {
    if (START.containsMatchIn(source)) return partial
    if (FULL.containsMatchIn(partial)) {
      val cut = partial.replaceFirst(FULL, "")
      // The label is only complete once text or a line break follows the colon.
      return cut
    }
    return if (couldBecomeLabel(partial)) "" else partial
  }

  private fun couldBecomeLabel(partial: String): Boolean {
    val t = partial.trimStart().lowercase()
    val body = t.removePrefix("**").removePrefix("__").trimStart()
    if (body.isEmpty()) return true
    // Text up to the colon (marks and spaces allowed before it) must be a prefix of a name.
    if (':' in body) return false
    val name = body.trimEnd('*', '_', ' ')
    if (name.length != body.length && name.isEmpty()) return false
    val hasTail = name.length != body.length
    return PREFIXES.any { if (hasTail) it == name else it.startsWith(name) }
  }
}
