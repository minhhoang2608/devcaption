package io.github.minhhoang2608.devcaption.domain

import java.time.Instant
import java.time.format.DateTimeFormatter

/**
 * Formats a [SessionDetail] as plain text or Markdown. Pure functions, no Android imports. Caption
 * text is emitted verbatim (no escaping, no trimming) so code and identifiers stay byte for byte.
 * [dateFormat] must carry a zone (`withZone(...)`). A READY [aiSummary] is written before the first
 * caption, verbatim; any other summary state leaves the export unchanged.
 */
object TranscriptExporter {
  const val SUMMARY_HEADING = "Tóm tắt"

  private fun readyText(aiSummary: SessionSummaryState): String? =
    aiSummary.text?.takeIf { aiSummary.status == SummaryStatus.READY && it.isNotBlank() }

  fun toText(
    detail: SessionDetail,
    speakerName: (Int) -> String,
    dateFormat: DateTimeFormatter,
    aiSummary: SessionSummaryState = SessionSummaryState.NONE,
  ): String = buildString {
    val s = detail.summary
    append(s.title).append('\n')
    append(dateFormat.format(Instant.ofEpochMilli(s.startedAtMillis))).append('\n')
    append(duration(s.durationSec)).append('\n')
    append('\n')
    readyText(aiSummary)?.let { raw ->
      val text = SummaryMarkdown.toPlainText(raw)
      append(SUMMARY_HEADING).append('\n').append(text)
      if (!text.endsWith('\n')) append('\n')
      append('\n')
    }
    for (seg in detail.segments) {
      val head = "[${offset(seg.startMs)}] ${speakerName(seg.speakerIndex)}: "
      val vi = seg.textVi
      if (vi.isNullOrBlank()) {
        append(head).append(seg.textEn).append('\n')
      } else {
        append(head).append(vi).append('\n')
        append("    ").append(seg.textEn).append('\n')
      }
    }
  }

  fun toMarkdown(
    detail: SessionDetail,
    speakerName: (Int) -> String,
    dateFormat: DateTimeFormatter,
    aiSummary: SessionSummaryState = SessionSummaryState.NONE,
  ): String = buildString {
    val s = detail.summary
    append("# ").append(s.title).append("\n\n")
    append('_').append(dateFormat.format(Instant.ofEpochMilli(s.startedAtMillis))).append("_\n")
    readyText(aiSummary)?.let { text ->
      append("\n## ").append(SUMMARY_HEADING).append("\n\n").append(text)
      if (!text.endsWith('\n')) append('\n')
    }
    for (seg in detail.segments) {
      append('\n')
      append("**[${offset(seg.startMs)}] ${speakerName(seg.speakerIndex)}**\n")
      val vi = seg.textVi
      if (vi.isNullOrBlank()) {
        append(seg.textEn).append('\n')
      } else {
        append(vi).append('\n')
        for (line in seg.textEn.split('\n')) append("> ").append(line).append('\n')
      }
    }
  }

  /** `mm:ss`, minutes not wrapped; negative clamped to 0. */
  internal fun offset(ms: Long): String {
    val total = (ms.coerceAtLeast(0) / 1000)
    return "%02d:%02d".format(total / 60, total % 60)
  }

  /** `mm:ss`, or `h:mm:ss` from one hour. */
  internal fun duration(sec: Int): String {
    val t = sec.coerceAtLeast(0)
    val h = t / 3600
    val m = (t % 3600) / 60
    val s = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
  }
}
