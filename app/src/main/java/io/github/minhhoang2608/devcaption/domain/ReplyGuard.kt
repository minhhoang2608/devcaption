package io.github.minhhoang2608.devcaption.domain

/**
 * Detects a model that chatted about a short text instead of translating it ("Dạ, tôi đã sẵn sàng.
 * Bạn có đoạn văn bản cần dịch không?"). Only short sources are judged; a long text is never
 * rejected.
 */
object ReplyGuard {
  private const val MAX_SOURCE_WORDS = 4

  private val viMeta =
    listOf(
      Regex("đoạn văn bản cần dịch", RegexOption.IGNORE_CASE),
      Regex("tôi đã sẵn sàng", RegexOption.IGNORE_CASE),
      Regex("bạn có .{0,40} cần dịch", RegexOption.IGNORE_CASE),
      Regex("^dùng để\\b", RegexOption.IGNORE_CASE),
      Regex("vui lòng cung cấp", RegexOption.IGNORE_CASE),
    )
  private val enMeta =
    listOf(
      Regex("text to translate", RegexOption.IGNORE_CASE),
      Regex("\\bI['’]m ready\\b", RegexOption.IGNORE_CASE),
      Regex("please provide", RegexOption.IGNORE_CASE),
      Regex("^used to\\b", RegexOption.IGNORE_CASE),
    )

  fun isChatReply(source: String, reply: String, direction: Direction): Boolean {
    val sourceWords = words(source)
    if (sourceWords == 0 || sourceWords > MAX_SOURCE_WORDS) return false
    if (words(reply) > maxOf(6, 4 * sourceWords)) return true
    val patterns = if (direction == Direction.EN_VI) viMeta else enMeta
    return patterns.any { it.containsMatchIn(reply.trim()) }
  }

  private fun words(s: String) = s.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
}
