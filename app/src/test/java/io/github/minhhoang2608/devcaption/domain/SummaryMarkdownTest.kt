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
  fun fenceLinesAreHiddenAndCodeIsKeptByteForByte() {
    val lines = SummaryMarkdown.parse("```bash\n./gradlew x\n```")
    assertEquals(listOf<SummaryLine>(SummaryLine.Code("./gradlew x")), lines)
  }

  @Test
  fun codeLinesIgnoreMarkdownRules() {
    val code = listOf("* a", "- b", "# c", "1. d", "**k**", "  indented", "")
    val lines = SummaryMarkdown.parse("Trước\n```\n" + code.joinToString("\n") + "\n```\nSau")
    assertEquals(SummaryLine.Paragraph("Trước"), lines.first())
    assertEquals(code.map { SummaryLine.Code(it) }, lines.subList(1, lines.size - 1))
    assertEquals(SummaryLine.Paragraph("Sau"), lines.last())
  }

  @Test
  fun unclosedFenceKeepsEveryLine() {
    val lines = SummaryMarkdown.parse("```\n* a\nb")
    assertEquals(listOf<SummaryLine>(SummaryLine.Code("* a"), SummaryLine.Code("b")), lines)
  }

  @Test
  fun plainTextHasTheCodeButNoFenceLine() {
    val plain = SummaryMarkdown.toPlainText("Chạy:\n```\n* a\n- b\n```")
    assertEquals("Chạy:\n* a\n- b", plain)
  }

  @Test
  fun numberedAndPlainEmptyGroupsAreNotShown() {
    val text =
      "**Các ý chính:**\n* A\n4. Câu hỏi còn mở\nKhông có câu hỏi nào được nêu bật.\nSố liệu:\nKhông có số liệu nào."
    val plain = SummaryMarkdown.toPlainText(text)
    assertFalse(plain.contains("Câu hỏi"))
    assertFalse(plain.contains("Số liệu"))
    assertTrue(SummaryMarkdown.parse(text).none { it.toString().contains("Câu hỏi") })
  }
}
