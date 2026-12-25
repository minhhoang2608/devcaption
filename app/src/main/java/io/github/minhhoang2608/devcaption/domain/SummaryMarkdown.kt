package io.github.minhhoang2608.devcaption.domain

/** One displayable line of a summary after the Markdown markers are read. */
sealed interface SummaryLine {
  data class Heading(val text: String) : SummaryLine

  data class Bullet(val text: String) : SummaryLine

  data class Numbered(val number: Int, val text: String) : SummaryLine

  data class Paragraph(val text: String) : SummaryLine

  /** A line inside a fenced code block, byte for byte. */
  data class Code(val text: String) : SummaryLine
}

/**
 * Reads the light Markdown an LLM puts in a summary (bold, `*`/`-` bullets, numbered lines, `#`
 * headings). The rules are conservative so spoken code survives: a bullet needs whitespace after
 * the marker, bold needs non-space text just inside `**`, and nothing inside backticks is touched.
 */
object SummaryMarkdown {
  private val BULLET = Regex("""^\s*[*\-•]\s+(.*)$""")
  private val NUMBERED = Regex("""^\s*(\d{1,3})[.)]\s+(.*)$""")
  private val HASH = Regex("""^\s*#{1,6}\s+(.*)$""")
  private val BOLD_ONLY = Regex("""^\s*\*\*(\S(?:.*\S)?)\*\*\s*$""")
  private val BOLD_LABEL = Regex("""^\s*\*\*(\S(?:[^*]*\S)?:)\*\*\s*(.*)$""")
  private val BOLD = Regex("""\*\*(?=\S)(.+?)(?<=\S)\*\*""")

  fun parse(text: String): List<SummaryLine> = buildList {
    var inFence = false
    for (raw in SummaryEmptyGroups.drop(text).lines()) {
      if (raw.trimStart().startsWith("```")) {
        // The fence line itself is never shown.
        inFence = !inFence
      } else if (inFence) {
        // Code inside a fence is kept byte for byte.
        add(SummaryLine.Code(raw))
      } else {
        addAll(parseLine(raw))
      }
    }
  }

  private fun parseLine(raw: String): List<SummaryLine> {
    if (raw.isBlank()) return emptyList()
    HASH.matchEntire(raw)?.let {
      return listOf(SummaryLine.Heading(strip(it.groupValues[1].trim())))
    }
    BULLET.matchEntire(raw)?.let {
      return listOf(SummaryLine.Bullet(strip(it.groupValues[1].trim())))
    }
    NUMBERED.matchEntire(raw)?.let {
      return listOf(
        SummaryLine.Numbered(it.groupValues[1].toInt(), strip(it.groupValues[2].trim()))
      )
    }
    BOLD_ONLY.matchEntire(raw)?.let { m ->
      // `**a** and **b**` is a sentence, not one bold line.
      if (!m.groupValues[1].contains("**")) return listOf(SummaryLine.Heading(m.groupValues[1]))
    }
    BOLD_LABEL.matchEntire(raw)?.let {
      val rest = it.groupValues[2].trim()
      return buildList {
        add(SummaryLine.Heading(it.groupValues[1]))
        if (rest.isNotEmpty()) add(SummaryLine.Paragraph(strip(rest)))
      }
    }
    return listOf(SummaryLine.Paragraph(strip(raw.trim())))
  }

  /** The summary without Markdown markers, for the .txt export. */
  fun toPlainText(text: String): String =
    parse(text).joinToString("\n") {
      when (it) {
        is SummaryLine.Heading -> it.text
        is SummaryLine.Bullet -> "• ${it.text}"
        is SummaryLine.Numbered -> "${it.number}. ${it.text}"
        is SummaryLine.Paragraph -> it.text
        is SummaryLine.Code -> it.text
      }
    }

  /** Removes `**bold**` markers outside backtick spans. */
  private fun strip(line: String): String {
    val out = StringBuilder()
    val parts = line.split('`')
    for ((i, part) in parts.withIndex()) {
      if (i > 0) out.append('`')
      // Odd parts are inside backticks, unless the last backtick is unclosed.
      val inCode = i % 2 == 1 && i < parts.size - 1
      out.append(if (inCode) part else BOLD.replace(part) { it.groupValues[1] })
    }
    return out.toString()
  }
}
