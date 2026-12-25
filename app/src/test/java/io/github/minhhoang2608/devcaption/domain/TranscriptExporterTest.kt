package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TranscriptExporterTest {
  private val fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneOffset.ofHours(7))
  private val name: (Int) -> String = { "Người ${it + 1}" }
  private val detail = runBlocking { FakeSessionRepository().session(1).first()!! }

  private fun seg(en: String, vi: String?, speaker: Int = 0, ms: Long = 0) =
    TranscriptSegment(1, 1, speaker, ms, en, vi, null)

  private fun with(vararg segs: TranscriptSegment) = detail.copy(segments = segs.toList())

  @Test
  fun textContainsTitleDateAndCaptionsInOrder() {
    val expected =
      "Sprint planning\n01/12/2026 09:00\n25:00\n\n" +
        "[00:00] Người 1: Hãy chuẩn bị kế hoạch rollback cho bản phát hành.\n" +
        "    Let's prepare a rollback plan for the release.\n" +
        "[00:08] Người 2: Chúng ta triển khai lên staging vào thứ Sáu.\n" +
        "    We deploy to staging on Friday.\n"
    assertEquals(expected, TranscriptExporter.toText(detail, name, fmt))
  }

  @Test
  fun markdownStartsWithTitleAndContainsEveryCaption() {
    val md = TranscriptExporter.toMarkdown(detail, name, fmt)
    assertTrue(md.startsWith("# Sprint planning\n"))
    assertTrue(md.contains("_01/12/2026 09:00_"))
    val parts =
      listOf(
        "**[00:00] Người 1**",
        "Hãy chuẩn bị kế hoạch rollback cho bản phát hành.",
        "> Let's prepare a rollback plan for the release.",
        "**[00:08] Người 2**",
        "Chúng ta triển khai lên staging vào thứ Sáu.",
        "> We deploy to staging on Friday.",
      )
    var from = 0
    for (p in parts) {
      val i = md.indexOf(p, from)
      assertTrue(i >= 0, "missing or out of order: $p")
      from = i
    }
  }

  @Test
  fun codeSurvivesByteForByte() {
    val en = "Run `npm ci` then `./gradlew assembleDebug` in __init__"
    val vi = "Chạy `npm ci` rồi `./gradlew assembleDebug` trong __init__"
    val d = with(seg(en, vi))
    val txt = TranscriptExporter.toText(d, name, fmt)
    val md = TranscriptExporter.toMarkdown(d, name, fmt)
    for (out in listOf(txt, md)) {
      assertTrue(out.contains(en))
      assertTrue(out.contains(vi))
    }
  }

  @Test
  fun emptySessionStillHasHeader() {
    val d = with()
    assertEquals(
      "Sprint planning\n01/12/2026 09:00\n25:00\n\n",
      TranscriptExporter.toText(d, name, fmt),
    )
    assertEquals(
      "# Sprint planning\n\n_01/12/2026 09:00_\n",
      TranscriptExporter.toMarkdown(d, name, fmt),
    )
  }

  @Test
  fun missingTranslationPrintsEnglishOnly() {
    for (vi in listOf(null, "  ")) {
      val d = with(seg("Hello", vi))
      assertTrue(TranscriptExporter.toText(d, name, fmt).endsWith("\n\n[00:00] Người 1: Hello\n"))
      assertTrue(
        TranscriptExporter.toMarkdown(d, name, fmt).endsWith("**[00:00] Người 1**\nHello\n")
      )
    }
  }

  @Test
  fun speakerNameLambdaIsUsed() {
    val d = with(seg("Hi", "Chào", speaker = 3))
    assertTrue(TranscriptExporter.toText(d, { "An" }, fmt).contains("[00:00] An: Chào"))
  }

  @Test
  fun multiLineEnglishQuotedPerLineInMarkdown() {
    val md = TranscriptExporter.toMarkdown(with(seg("a\nb", "x")), name, fmt)
    assertTrue(md.endsWith("x\n> a\n> b\n"))
  }

  @Test
  fun offsetFormatting() {
    assertEquals("00:00", TranscriptExporter.offset(0))
    assertEquals("00:08", TranscriptExporter.offset(8_000))
    assertEquals("75:03", TranscriptExporter.offset(4_503_000))
    assertEquals("00:00", TranscriptExporter.offset(-5))
  }

  @Test
  fun durationFormatting() {
    assertEquals("25:00", TranscriptExporter.duration(1500))
    assertEquals("1:02:05", TranscriptExporter.duration(3725))
  }

  private val summaryText =
    "Deploy xong.\n```bash\nkubectl get pods -n prod\n```\nLỗi `ORDER_ID` null."

  private fun ready(text: String = summaryText) =
    SessionSummaryState(text, SummaryStatus.READY, null, 1L)

  @Test
  fun markdownReadySummaryBeforeFirstCaptionWithFenceIntact() {
    val md = TranscriptExporter.toMarkdown(detail, name, fmt, ready())
    val h = md.indexOf("## Tóm tắt")
    val t = md.indexOf(summaryText)
    val c = md.indexOf("**[00:00]")
    assertTrue(h in 0 until t)
    assertTrue(t < c)
  }

  @Test
  fun textReadySummaryBeforeFirstCaptionWithCodeAndNoFenceLine() {
    val txt = TranscriptExporter.toText(detail, name, fmt, ready())
    val h = txt.indexOf("Tóm tắt\n")
    // The .txt keeps the code but not the fence lines.
    val t = txt.indexOf(summaryText.replace("```bash\n", "").replace("\n```", ""))
    val c = txt.indexOf("[00:00]")
    assertTrue(h in 0 until t)
    assertTrue(t < c)
  }

  @Test
  fun textExportHasNoMarkdownMarkersButKeepsCode() {
    val raw = SummaryFixtures.PHONE_REPLY + "\nDùng a ** b nhé"
    val txt = TranscriptExporter.toText(detail, name, fmt, ready(raw))
    assertFalse(txt.contains("**") && !txt.contains("a ** b"))
    assertFalse(txt.contains("Chủ đề cuộc họp:**"))
    assertTrue(txt.lines().none { it.startsWith("* ") || it.startsWith("- ") })
    assertTrue(txt.contains("a ** b"))
    val md = TranscriptExporter.toMarkdown(detail, name, fmt, ready(raw))
    assertTrue(md.contains("## Tóm tắt\n\n$raw"))
  }

  @Test
  fun nonReadySummaryExportsExactlyAsBefore() {
    val states =
      listOf(
        SessionSummaryState.NONE,
        SessionSummaryState("old", SummaryStatus.PENDING, null, 1L),
        SessionSummaryState("old", SummaryStatus.FAILED, SummaryFailure.values().first(), 1L),
      )
    for (st in states) {
      assertEquals(
        TranscriptExporter.toText(detail, name, fmt),
        TranscriptExporter.toText(detail, name, fmt, st),
      )
      assertEquals(
        TranscriptExporter.toMarkdown(detail, name, fmt),
        TranscriptExporter.toMarkdown(detail, name, fmt, st),
      )
    }
  }

  @Test
  fun readySummaryOnEmptySessionStillWritten() {
    val d = with()
    assertTrue(TranscriptExporter.toMarkdown(d, name, fmt, ready()).contains(summaryText))
    assertTrue(
      TranscriptExporter.toText(d, name, fmt, ready()).contains("kubectl get pods -n prod")
    )
  }
}
