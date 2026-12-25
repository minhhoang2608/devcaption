package io.github.minhhoang2608.devcaption.domain

/**
 * Post-processing of a summary reply: removes groups that do not fit the session (decisions and
 * tasks of a one-person talk) and a title above the first group. Fence-aware, never touches code.
 */
object SummaryGroups {
  private val KNOWN =
    listOf("chủ đề", "ý chính", "quyết định", "việc cần làm", "số liệu", "câu hỏi")

  /** Removes every group whose name starts with one of [prefixes], with its lines. */
  fun dropGroups(text: String, prefixes: List<String>): String {
    val lines = text.lines()
    val out = ArrayList<String>(lines.size)
    var inFence = false
    var dropping = false
    for (line in lines) {
      if (line.trimStart().startsWith("```")) {
        inFence = !inFence
        if (!dropping) out.add(line)
        continue
      }
      if (!inFence) {
        val heading = SummaryEmptyGroups.heading(line)
        if (heading != null) dropping = prefixes.any { heading.name.startsWith(it) }
      }
      if (!dropping) out.add(line)
    }
    return out.joinToString("\n")
  }

  /** Removes heading-only lines above the first known group heading. */
  fun dropTitle(text: String): String {
    val lines = text.lines()
    var inFence = false
    var firstGroup = -1
    for ((i, line) in lines.withIndex()) {
      if (line.trimStart().startsWith("```")) inFence = !inFence
      if (inFence) continue
      val heading = SummaryEmptyGroups.heading(line) ?: continue
      if (KNOWN.any { heading.name.contains(it) }) {
        firstGroup = i
        break
      }
    }
    if (firstGroup <= 0) return text
    val head =
      lines.subList(0, firstGroup).filter { line ->
        val h = SummaryEmptyGroups.heading(line)
        h == null || h.inlineRest.isNotBlank()
      }
    return (head + lines.subList(firstGroup, lines.size)).joinToString("\n").trimStart('\n')
  }
}
