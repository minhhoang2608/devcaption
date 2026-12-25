package io.github.minhhoang2608.devcaption.domain

/**
 * Removes the summary groups (decisions, tasks, figures, open questions) whose only content says
 * there is nothing to list, such as "Không có câu hỏi nào được nêu rõ." Narrow on purpose: a group
 * with any other item, and real content that merely starts with "Không có", is never touched.
 */
object SummaryEmptyGroups {
  private val NAMES = listOf("quyết định", "việc cần làm", "số liệu", "câu hỏi còn mở")
  private val NAMES_ALL = NAMES + listOf("chủ đề", "các ý chính")

  private val HASH = Regex("""^\s*#{1,6}\s+(.*)$""")
  private val BOLD_ONLY = Regex("""^\s*\*\*(\S(?:.*\S)?)\*\*\s*$""")
  private val BOLD_LABEL = Regex("""^\s*\*\*(\S(?:[^*]*\S)?:)\*\*\s*(.*)$""")
  private val BOLD_COLON_OUT = Regex("""^\s*\*\*(\S(?:[^*]*\S)?)\*\*:\s*(.*)$""")
  private val BULLET_BOLD = Regex("""^\s*[*\-•]\s+\*\*(\S(?:[^*]*\S)?:?)\*\*:?\s*(.*)$""")
  private val PLAIN = Regex("""^\s*([^\s*#\-•][^:]{0,60}):\s*(.*)$""")
  private val LISTED_LABEL =
    Regex("""^\s*(?:[*\-•]|\d{1,3}[.)])\s+\**([^:*#]{1,60}?):\**\s*(.*)$""")
  private val PARENTHETICAL = Regex("""\s*\([^)]*\)""")
  private val LEADING_MARKER = Regex("""^(?:[*\-•]|\d{1,3}[.)]|[ivx]{1,4}\.)\s+""")
  private val HEADING_NAMES
    get() = NAMES_ALL

  private val CJK = Regex("""[\p{IsHan}\p{IsHiragana}\p{IsKatakana}\p{IsHangul}]""")
  private val MARKER = Regex("""^\s*(?:[*\-•]|\d{1,3}[.)])\s+""")
  private val EMPTY_START = Regex("""^(?:(?:không|chưa) có|không\b[^.]*được (?:nhắc|nêu|đề cập))""")
  private val BARE = Regex("""^(không|chưa) có[\s.!]*$""")
  private val NOUN =
    Regex(
      "nhóm|nào|rõ ràng|trong bản ghi|được (nêu|nhắc|đề cập|chốt|giao|thống nhất)|" +
        "quyết định|việc|nhiệm vụ|số liệu|con số|câu hỏi"
    )

  internal class Heading(val name: String, val inlineRest: String)

  fun drop(text: String): String {
    val lines = text.lines()
    val out = ArrayList<String>(lines.size)
    var inFence = false
    var i = 0
    while (i < lines.size) {
      val line = lines[i]
      if (line.trimStart().startsWith("```")) inFence = !inFence
      val heading = if (inFence) null else heading(line)
      if (heading == null || NAMES.none { heading.name.startsWith(it) }) {
        out.add(line)
        i++
        continue
      }
      var end = i + 1
      while (
        end < lines.size &&
          lines[end].trimStart().startsWith("```").not() &&
          (heading(lines[end]) == null || isEmptyItem(lines[end]))
      ) end++
      val items = ArrayList<String>()
      if (heading.inlineRest.isNotBlank()) items.add(heading.inlineRest)
      for (k in i + 1 until end) {
        val l = lines[k]
        if (l.isBlank()) continue
        // A plain line continues the item before it only when that one is not finished yet.
        if (
          items.isNotEmpty() &&
            !MARKER.containsMatchIn(l) &&
            items.last().trimEnd().last() !in ".!?)"
        )
          items[items.size - 1] += " " + l.trim()
        else items.add(l)
      }
      if (items.size == 1 && isEmptyItem(items[0])) {
        i = end
      } else {
        for (k in i until end) out.add(lines[k])
        i = end
      }
    }
    return out.joinToString("\n")
  }

  internal fun heading(line: String): Heading? {
    HASH.matchEntire(line)?.let {
      return Heading(name(it.groupValues[1]), "")
    }
    BOLD_LABEL.matchEntire(line)?.let {
      return Heading(name(it.groupValues[1]), it.groupValues[2])
    }
    BOLD_COLON_OUT.matchEntire(line)?.let {
      return Heading(name(it.groupValues[1]), it.groupValues[2])
    }
    BOLD_ONLY.matchEntire(line)?.let {
      if (!it.groupValues[1].contains("**")) return Heading(name(it.groupValues[1]), "")
    }
    // Bullet + bold label and plain "H:" lines: only known group names, so a sentence never is one.
    BULLET_BOLD.matchEntire(line)?.let {
      val n = name(it.groupValues[1])
      if (HEADING_NAMES.any(n::startsWith)) return Heading(n, it.groupValues[2])
    }
    PLAIN.matchEntire(line)?.let {
      val n = name(it.groupValues[1])
      if (HEADING_NAMES.any(n::startsWith)) return Heading(n, it.groupValues[2])
    }
    // "4. Câu hỏi còn mở: ..." and "- Câu hỏi còn mở:" (no bold).
    LISTED_LABEL.matchEntire(line)?.let {
      val n = name(it.groupValues[1])
      if (HEADING_NAMES.any(n::startsWith)) return Heading(n, it.groupValues[2])
    }
    // A whole line that is exactly a group name, with or without marker, bold or colon.
    val bare = name(PARENTHETICAL.replace(line, ""))
    if (bare in HEADING_NAMES) return Heading(bare, "")
    return null
  }

  internal fun name(raw: String): String {
    var n = raw.lowercase().replace(Regex("""[:"'“”()*_]"""), "").trim()
    n = n.trimStart { it.isWhitespace() }
    n = n.replace(LEADING_MARKER, "")
    n = n.trimStart { !it.isLetterOrDigit() }
    return n.trimEnd { it == '.' || it == ':' || it.isWhitespace() }
  }

  private fun isEmptyItem(item: String): Boolean {
    val body =
      item
        .replace(CJK, "")
        .replace(MARKER, "")
        .replace("**", "")
        .trim('*', '_', ' ')
        .trim()
        .removePrefix("(")
        .replace(")", "")
        .trim()
        .lowercase()
    if (!EMPTY_START.containsMatchIn(body)) return false
    val first = body.split(Regex("""(?<=[.!])\s+"""), limit = 2)[0]
    if (BARE.matches(first)) return true
    return NOUN.containsMatchIn(first)
  }
}
