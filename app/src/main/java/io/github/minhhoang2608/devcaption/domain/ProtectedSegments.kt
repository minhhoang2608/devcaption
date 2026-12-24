package io.github.minhhoang2608.devcaption.domain

/** Result of [ProtectedSegments.mask]: [text] with `⟦n⟧` placeholders and the originals. */
data class Masked(val text: String, val segments: List<String>)

/** Why [ProtectedSegments.restore] rejected a translation. [code] is the stable error code. */
enum class PlaceholderError(val code: String) {
  UNKNOWN("placeholder_unknown"),
  DUPLICATED("placeholder_duplicated"),
  MISSING("placeholder_missing"),
}

/** Result of [ProtectedSegments.restore]. */
sealed interface RestoreResult {
  data class Ok(val text: String) : RestoreResult

  /** [index] is the offending placeholder index, when it could be determined. */
  data class Invalid(val error: PlaceholderError, val index: Int?) : RestoreResult
}

/**
 * Masks technical segments (code, URLs, commands, logs, paths, error codes, identifiers) before any
 * engine sees the text and restores them byte for byte afterwards. Rules and their priority are
 * defined in `tests/golden/README.md`. Pure Kotlin, no Android imports.
 *
 * Text that already contains `⟦n⟧` is left as it is; [restore] may then report a duplicate or
 * unknown placeholder.
 */
object ProtectedSegments {
  private const val OPEN = '⟦'
  private const val CLOSE = '⟧'

  fun placeholder(index: Int): String = "$OPEN$index$CLOSE"

  private val EXTENSIONS =
    setOf(
      "kt",
      "kts",
      "java",
      "xml",
      "gradle",
      "json",
      "yaml",
      "yml",
      "toml",
      "properties",
      "md",
      "txt",
      "log",
      "sql",
      "sh",
      "ts",
      "tsx",
      "js",
      "jsx",
      "py",
      "html",
      "css",
      "lock",
      "apk",
    )
  private val EXT_ALT = EXTENSIONS.joinToString("|")

  private const val NOT_WORD_BEFORE = "(?<![\\p{L}\\p{N}_])"
  private const val NOT_WORD_AFTER = "(?![\\p{L}\\p{N}_])"

  private val INLINE_CODE = Regex("`[^`\\n\\r]+`")
  private val URL = Regex("$NOT_WORD_BEFORE(?:https?://|www\\.)\\S+")
  private val EMAIL = Regex("$NOT_WORD_BEFORE[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+")

  private val COMMAND_WORDS =
    listOf(
      "git",
      "npm",
      "npx",
      "yarn",
      "pnpm",
      "./gradlew",
      "gradle",
      "docker",
      "kubectl",
      "curl",
      "adb",
      "pip",
      "python",
      "node",
      "cd",
      "ls",
      "sudo",
      "brew",
    )
  private val COMMAND_LINE =
    Regex("^(?:\\$ |(?:${COMMAND_WORDS.joinToString("|") { Regex.escape(it) }}) )")
  private val STACK_AT = Regex("^at\\s+[\\w$<>.]+\\([^()\\s]+:\\d+\\)")
  private val STACK_EXCEPTION = Regex("^(?:[\\w$]+\\.)+[\\w$]*(?:Exception|Error):")
  private val LOG_DATE = Regex("^\\d{4}-\\d{2}-\\d{2}[ T]\\d{2}:\\d{2}")
  private val LOG_LEVEL = Regex("^(?:ERROR|WARN|INFO|DEBUG|FATAL)$NOT_WORD_AFTER")

  private val ABSOLUTE_PATH =
    Regex(
      "(?:(?<=^)|(?<=[\\s(\\[\"'=]))(?:/|\\./|\\.\\./|~/)\\S*|$NOT_WORD_BEFORE[A-Za-z]:\\\\\\S*"
    )
  private val SLASH_PATH =
    Regex("(?<![\\p{L}\\p{N}_/.~\\\\-])[\\w.-]+(?:/[\\w.-]+)+$NOT_WORD_AFTER")
  private val BRANCH =
    Regex(
      "(?<![\\p{L}\\p{N}_/.~\\\\-])(?:feat|fix|chore|bugfix|hotfix|release)/[\\w./-]+$NOT_WORD_AFTER"
    )
  private val FILE_NAME =
    Regex("(?<![\\p{L}\\p{N}_/.\\\\-])[\\w-]+(?:\\.[\\w-]+)*\\.(?:$EXT_ALT)$NOT_WORD_AFTER")

  private val HTTP_CODE = Regex("${NOT_WORD_BEFORE}HTTP \\d{3}$NOT_WORD_AFTER")
  private val ERROR_CODE = Regex("$NOT_WORD_BEFORE[A-Z]{1,4}-?\\d{3,}$NOT_WORD_AFTER")
  private val ERRNO =
    Regex(
      "$NOT_WORD_BEFORE(?:ENOENT|EACCES|EPERM|ECONNREFUSED|ECONNRESET|ETIMEDOUT|EADDRINUSE)" +
        NOT_WORD_AFTER
    )
  private val VERSION =
    Regex(
      "$NOT_WORD_BEFORE" +
        "v?\\d+\\.\\d+\\.\\d+(?:-[A-Za-z0-9]+(?:\\.[A-Za-z0-9]+)*)?(?![\\p{L}\\p{N}_]|\\.\\d)"
    )

  private val CALL = Regex("$NOT_WORD_BEFORE(?:[A-Za-z_]\\w*\\.)*[A-Za-z_]\\w*\\(\\)")
  private val MEMBER_CHAIN =
    Regex("(?<![\\p{L}\\p{N}_.])[A-Za-z_]\\w*(?:\\.[A-Za-z_]\\w*){2,}$NOT_WORD_AFTER")
  private val TOKEN = Regex("$NOT_WORD_BEFORE[A-Za-z_][A-Za-z0-9_]*$NOT_WORD_AFTER")
  private val ISSUE = Regex("(?<![\\p{L}\\p{N}_&])#\\d+$NOT_WORD_AFTER")
  private val MENTION = Regex("$NOT_WORD_BEFORE@[A-Za-z0-9_][A-Za-z0-9_-]*$NOT_WORD_AFTER")

  private val PLACEHOLDER = Regex("$OPEN(\\d+)$CLOSE")

  private class Line(val start: Int, val end: Int, val indent: Int)

  private fun lines(text: String): List<Line> {
    val result = ArrayList<Line>()
    var start = 0
    while (start <= text.length) {
      var nl = text.indexOf('\n', start)
      if (nl < 0) nl = text.length
      var end = nl
      if (end > start && text[end - 1] == '\r') end--
      var indent = start
      while (indent < end && (text[indent] == ' ' || text[indent] == '\t')) indent++
      result.add(Line(start, end, indent))
      start = nl + 1
    }
    return result
  }

  /** Accepts spans that do not overlap an already accepted one (higher rules go first). */
  private class Spans {
    private val accepted = ArrayList<IntRange>()

    fun add(start: Int, endExclusive: Int) {
      if (endExclusive <= start) return
      if (accepted.any { start < it.last + 1 && it.first < endExclusive }) return
      accepted.add(start until endExclusive)
    }

    fun sorted(): List<IntRange> = accepted.sortedBy { it.first }
  }

  /** Length of [s] after dropping trailing `.,;:!?` and unbalanced `)` (and `)` after `?` etc.). */
  private fun trimmedLength(s: String, trimParen: Boolean = true): Int {
    var end = s.length
    while (end > 0) {
      val c = s[end - 1]
      if (c in ".,;:!?") {
        end--
      } else if (trimParen && c == ')') {
        val body = s.substring(0, end)
        if (body.count { it == ')' } > body.count { it == '(' }) end-- else break
      } else {
        break
      }
    }
    return end
  }

  private fun Spans.addMatches(
    text: String,
    regex: Regex,
    trim: Boolean = false,
    accept: (String) -> Boolean = { true },
  ) {
    for (m in regex.findAll(text)) {
      var value = m.value
      if (trim) value = value.substring(0, trimmedLength(value))
      if (value.isNotEmpty() && accept(value)) add(m.range.first, m.range.first + value.length)
    }
  }

  private fun hasKnownExtension(name: String) =
    name.contains('.') && name.substringAfterLast('.') in EXTENSIONS

  fun mask(text: String): Masked {
    val ordered = protectedRanges(text)
    if (ordered.isEmpty()) return Masked(text, emptyList())
    val out = StringBuilder()
    val segments = ArrayList<String>(ordered.size)
    var pos = 0
    for (range in ordered) {
      out.append(text, pos, range.first)
      out.append(placeholder(segments.size))
      segments.add(text.substring(range.first, range.last + 1))
      pos = range.last + 1
    }
    out.append(text, pos, text.length)
    return Masked(out.toString(), segments)
  }

  /** The protected ranges of [text] (UTF-16, inclusive ends), sorted and non-overlapping. */
  fun protectedRanges(text: String): List<IntRange> {
    if (text.isEmpty()) return emptyList()
    val spans = Spans()
    val lines = lines(text)

    // 1. Fenced code blocks.
    var i = 0
    while (i < lines.size) {
      val open = lines[i]
      val fence = fenceOf(text, open)
      if (fence == null) {
        i++
        continue
      }
      var j = i + 1
      while (j < lines.size && fenceOf(text, lines[j]) != fence) j++
      if (j < lines.size) {
        spans.add(open.indent, lines[j].end)
        i = j + 1
      } else {
        i++
      }
    }

    // 1b. Indented code blocks (CommonMark): lines indented by 4+ spaces or a tab, at the start of
    // the text or after a blank line, so they never interrupt a paragraph. Blank lines inside the
    // block belong to it; the first line's leading whitespace stays outside, as for whole lines.
    i = 0
    while (i < lines.size) {
      val first = lines[i]
      val afterBreak = i == 0 || lines[i - 1].indent >= lines[i - 1].end
      if (!afterBreak || !isCodeIndented(text, first)) {
        i++
        continue
      }
      var last = i
      var j = i + 1
      while (j < lines.size) {
        val line = lines[j]
        if (isCodeIndented(text, line)) last = j else if (line.indent < line.end) break
        j++
      }
      spans.add(first.indent, lines[last].end)
      i = last + 1
    }

    // 2. Inline code.
    spans.addMatches(text, INLINE_CODE)

    // 3. URLs and e-mail addresses.
    spans.addMatches(text, URL, trim = true)
    spans.addMatches(text, EMAIL)

    // 4. Whole-line segments.
    for (line in lines) {
      if (line.indent >= line.end) continue
      val content = text.substring(line.indent, line.end)
      if (
        COMMAND_LINE.containsMatchIn(content) ||
          STACK_AT.containsMatchIn(content) ||
          STACK_EXCEPTION.containsMatchIn(content) ||
          content.startsWith("Caused by:") ||
          LOG_DATE.containsMatchIn(content) ||
          LOG_LEVEL.containsMatchIn(content)
      ) {
        spans.add(line.indent, line.end)
      }
    }

    // 5. Paths and file names.
    spans.addMatches(text, ABSOLUTE_PATH, trim = true)
    spans.addMatches(text, BRANCH, trim = true)
    spans.addMatches(text, SLASH_PATH, trim = true) { value ->
      val parts = value.split('/')
      parts.size >= 3 || hasKnownExtension(parts.last())
    }
    spans.addMatches(text, FILE_NAME, trim = true)

    // 6. Error codes and versions.
    spans.addMatches(text, HTTP_CODE)
    spans.addMatches(text, ERROR_CODE)
    spans.addMatches(text, ERRNO)
    spans.addMatches(text, VERSION)

    // 7. Identifiers.
    spans.addMatches(text, CALL)
    spans.addMatches(text, MEMBER_CHAIN) { !hasKnownExtension(it) }
    spans.addMatches(text, TOKEN) { isIdentifier(it) }
    spans.addMatches(text, ISSUE)
    spans.addMatches(text, MENTION)

    return spans.sorted()
  }

  /** A non-blank line whose indentation is at least 4 columns (a tab counts as 4). */
  private fun isCodeIndented(text: String, line: Line): Boolean {
    if (line.indent >= line.end) return false
    var columns = 0
    for (k in line.start until line.indent) columns += if (text[k] == '\t') 4 else 1
    return columns >= 4
  }

  private fun fenceOf(text: String, line: Line): String? {
    if (line.indent >= line.end) return null
    return when {
      text.startsWith("```", line.indent) -> "```"
      text.startsWith("~~~", line.indent) -> "~~~"
      else -> null
    }
  }

  private fun isIdentifier(token: String): Boolean {
    if ('_' in token) return token.any { it.isLetter() }
    val first = token[0]
    val rest = token.substring(1)
    return when {
      first.isLowerCase() -> rest.any { it.isUpperCase() } // camelCase
      first.isUpperCase() -> rest.any { it.isUpperCase() } && rest.any { it.isLowerCase() }
      else -> false
    }
  }

  /**
   * The readable part of a reply that is still arriving: text after a placeholder that has not
   * closed yet is cut off, complete placeholders get their originals back, and unknown ones are
   * left out. Never shows a partial `⟦n⟧`.
   */
  fun restorePartial(partial: String, segments: List<String>): String {
    val open = partial.lastIndexOf(OPEN)
    val visible =
      if (open >= 0 && partial.indexOf(CLOSE, open) < 0) partial.substring(0, open) else partial
    return PLACEHOLDER.replace(visible) { m ->
      m.groupValues[1].toIntOrNull()?.let { segments.getOrNull(it) } ?: ""
    }
  }

  /**
   * Like [restore] for a summary, which may leave a placeholder out or repeat it: every known `⟦n⟧`
   * gets its original back. Only an unknown index makes the reply invalid.
   */
  fun restoreSummary(summary: String, segments: List<String>): RestoreResult {
    for (m in PLACEHOLDER.findAll(summary)) {
      val index = m.groupValues[1].toIntOrNull()
      if (index == null || index >= segments.size) {
        return RestoreResult.Invalid(PlaceholderError.UNKNOWN, index)
      }
    }
    return RestoreResult.Ok(PLACEHOLDER.replace(summary) { segments[it.groupValues[1].toInt()] })
  }

  /** Puts the originals back. Checks: unknown index, then duplicated, then missing. */
  fun restore(translated: String, segments: List<String>): RestoreResult {
    val matches = PLACEHOLDER.findAll(translated).toList()
    val counts = HashMap<Int, Int>()
    for (m in matches) {
      val index = m.groupValues[1].toIntOrNull()
      if (index == null || index >= segments.size) {
        return RestoreResult.Invalid(PlaceholderError.UNKNOWN, index)
      }
      counts[index] = (counts[index] ?: 0) + 1
    }
    counts.entries
      .filter { it.value > 1 }
      .minByOrNull { it.key }
      ?.let {
        return RestoreResult.Invalid(PlaceholderError.DUPLICATED, it.key)
      }
    for (index in segments.indices) {
      if (index !in counts) return RestoreResult.Invalid(PlaceholderError.MISSING, index)
    }
    val out = StringBuilder()
    var pos = 0
    for (m in matches) {
      out.append(translated, pos, m.range.first)
      out.append(segments[m.groupValues[1].toInt()])
      pos = m.range.last + 1
    }
    out.append(translated, pos, translated.length)
    return RestoreResult.Ok(out.toString())
  }
}
