package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SummaryMarkdownTest {
  @Test
  fun fixtureBecomesHeadingsAndRows() {
    val lines = SummaryMarkdown.parse(SummaryFixtures.PHONE_REPLY)
    assertEquals(SummaryLine.Heading("Chủ đề cuộc họp:"), lines[0])
    assertEquals(SummaryLine.Paragraph("Hướng dẫn dùng terminal"), lines[1])
    assertEquals(SummaryLine.Heading("Các ý chính:"), lines[2])
    assertEquals(SummaryLine.Bullet("Mở terminal và chạy lệnh"), lines[3])
    assertTrue(lines.contains(SummaryLine.Numbered(1, "Cài đặt")))
    assertTrue(lines.contains(SummaryLine.Numbered(2, "Chạy thử")))
    val plain = SummaryMarkdown.toPlainText(SummaryFixtures.PHONE_REPLY)
    assertFalse(plain.contains("**"))
    assertTrue(plain.lines().none { it.startsWith("* ") || it.startsWith("- ") })
  }

  @Test
  fun spokenCodeStaysByteForByte() {
    for (s in listOf("a ** b", "*.kt", "dùng `**kwargs**` nhé", "a ** b ** c", "Chạy a ** b")) {
      assertEquals(listOf<SummaryLine>(SummaryLine.Paragraph(s)), SummaryMarkdown.parse(s), s)
    }
  }

  @Test
  fun hashHeadingAndPlainText() {
    assertEquals(
      listOf<SummaryLine>(SummaryLine.Heading("Tiêu đề")),
      SummaryMarkdown.parse("## Tiêu đề"),
    )
    assertEquals("Chỉ văn bản\nHai dòng", SummaryMarkdown.toPlainText("Chỉ văn bản\nHai dòng"))
  }

  @Test
  fun inlineBoldIsStripped() {
    assertEquals(
      listOf<SummaryLine>(SummaryLine.Paragraph("a và b")),
      SummaryMarkdown.parse("**a** và **b**"),
    )
  }

  @Test
  fun fencedCodeIsKept() {
    val t = "```\n* a\n- b\n```"
    assertEquals(t, SummaryMarkdown.toPlainText(t))
  }
}
