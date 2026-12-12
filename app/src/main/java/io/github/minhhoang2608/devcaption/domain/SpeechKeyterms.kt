package io.github.minhhoang2608.devcaption.domain

/**
 * Key terms sent to the speech engine (Deepgram `keyterm`, Soniox `context.terms`) so it hears IT
 * names and the user's own terms right. Deepgram advises 20 to 50 terms within 500 tokens, with
 * proper nouns capitalised, so the list is short and puts the rare names first.
 */
object SpeechKeyterms {
  const val MAX_TERMS = 50
  const val MAX_TOKENS = 450
  private const val MAX_TERM_CHARS = 60

  /**
   * IT product and company names that speech engines often mishear ("Claude Code" as "Cloud Code").
   */
  val BUILT_IN: List<String> =
    listOf(
      "Claude",
      "Claude Code",
      "Anthropic",
      "OpenAI",
      "ChatGPT",
      "OpenRouter",
      "Deepgram",
      "GitHub",
      "GitLab",
      "Copilot",
      "Cursor",
      "Gemini",
      "Kubernetes",
      "Kotlin",
      "Jetpack Compose",
      "TypeScript",
      "PostgreSQL",
      "Terraform",
      "Jira",
      "Figma",
    )

  /** Built-in names that are also plain English words, so ML Kit may translate them. */
  private val COMMON_WORDS = setOf("Cursor", "Gemini", "Copilot")

  /**
   * The built-in names as keep-English glossary entries for ML Kit, which matches terms ignoring
   * case, so names that are also plain words are left out.
   */
  val KEEP_ENGLISH_ENTRIES: List<GlossaryEntry> =
    BUILT_IN.filter { it !in COMMON_WORDS }
      .map { GlossaryEntry(term = it, translation = it, keepEnglish = true) }

  /**
   * The built-in names, then the glossary terms, newest first so terms the user added lead. Terms
   * of more than one word or with capitals, digits or symbols come before plain lowercase words,
   * which speech engines already know. No duplicates (ignoring case), at most [MAX_TERMS] terms and
   * about [MAX_TOKENS] tokens.
   */
  fun select(glossary: List<GlossaryEntry>): List<String> {
    val newest = glossary.sortedByDescending { it.id }.map { it.term.trim() }
    val (distinctive, plain) = newest.partition { !isPlainWord(it) }
    val seen = HashSet<String>()
    val out = mutableListOf<String>()
    var tokens = 0
    for (term in BUILT_IN + distinctive + plain) {
      if (out.size == MAX_TERMS) break
      if (term.isEmpty() || term.length > MAX_TERM_CHARS) continue
      if (!seen.add(term.lowercase())) continue
      val cost = estimateTokens(term)
      if (tokens + cost > MAX_TOKENS) continue
      tokens += cost
      out += term
    }
    return out
  }

  /** A rough upper bound: about one token per four characters of each word. */
  internal fun estimateTokens(term: String): Int =
    term.split(' ').filter { it.isNotEmpty() }.sumOf { (it.length + 3) / 4 }.coerceAtLeast(1)

  private fun isPlainWord(term: String): Boolean = term.all { it.isLowerCase() }
}
