package io.github.minhhoang2608.devcaption.domain

/**
 * Removes the summary groups (decisions, tasks, figures, open questions) whose only content says
 * there is nothing to list, such as "Không có câu hỏi nào được nêu rõ." Narrow on purpose: a group
 * with any other item, and real content that merely starts with "Không có", is never touched.
 */
object SummaryEmptyGroups {
  private val HASH = Regex("""^\s*#{1,6}\s+(.*)$""")
  private val BOLD_ONLY = Regex("""^\s*\*\*(\S(?:.*\S)?)\*\*\s*$""")
  private val BOLD_LABEL = Regex("""^\s*\*\*(\S(?:[^*]*\S)?:)\*\*\s*(.*)$""")
  private val MARKER = Regex("""^\s*(?:[*\-•]|\d{1,3}[.)])\s+""")
  private val NAMES = listOf("quyết định", "việc cần làm", "số liệu", "câu hỏi còn mở")
  private val EMPTY_START = Regex("""^(không|chưa) có""")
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
          heading(lines[end]) == null
      ) end++
      val items = buildList {
        if (heading.inlineRest.isNotBlank()) add(heading.inlineRest)
        for (k in i + 1 until end) if (lines[k].isNotBlank()) add(lines[k])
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
    BOLD_ONLY.matchEntire(line)?.let {
      if (!it.groupValues[1].contains("**")) return Heading(name(it.groupValues[1]), "")
    }
    return null
  }

  internal fun name(raw: String): String =
    raw.lowercase().replace(Regex("""[:"'“”()*]"""), "").trim()

  private fun isEmptyItem(item: String): Boolean {
    val body = item.replace(MARKER, "").trim().removePrefix("(").replace(")", "").trim().lowercase()
    if (!EMPTY_START.containsMatchIn(body)) return false
    val first = body.split(Regex("""(?<=[.!])\s+"""), limit = 2)[0]
    if (BARE.matches(first)) return true
    return NOUN.containsMatchIn(first)
  }
}
