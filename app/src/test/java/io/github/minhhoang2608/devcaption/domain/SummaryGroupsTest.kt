package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SummaryGroupsTest {
  private val drop = listOf("quyết định", "việc cần làm")

  @Test
  fun dropsDecisionAndTaskGroupsWithTheirItems() {
    val text =
      "## Chủ đề\nA\n## Quyết định đã chốt\n- x\n**Việc cần làm:**\n- y\n## Số liệu\n- 10 phút"
    assertEquals("## Chủ đề\nA\n## Số liệu\n- 10 phút", SummaryGroups.dropGroups(text, drop))
  }

  @Test
  fun dropsInlineBoldGroup() {
    val text = "**Chủ đề:** A\n**Việc cần làm:** làm gì đó\n**Số liệu:** 3"
    assertEquals("**Chủ đề:** A\n**Số liệu:** 3", SummaryGroups.dropGroups(text, drop))
  }

  @Test
  fun leavesFencedCodeAlone() {
    val text = "## Chủ đề\n```\n## Quyết định\nx\n```"
    assertEquals(text, SummaryGroups.dropGroups(text, drop))
  }

  @Test
  fun dropsTitleAboveFirstGroup() {
    assertEquals("## Chủ đề\nA", SummaryGroups.dropTitle("# Cuộc họp kỹ thuật\n\n## Chủ đề\nA"))
    assertEquals("**Chủ đề:** A", SummaryGroups.dropTitle("**Cuộc họp kỹ thuật**\n**Chủ đề:** A"))
  }

  @Test
  fun keepsSummaryThatStartsWithAGroupAndPlainText() {
    val ok = "## Chủ đề\nA"
    assertEquals(ok, SummaryGroups.dropTitle(ok))
    val plain = "Mở đầu ngắn\n## Chủ đề\nA"
    assertEquals(plain, SummaryGroups.dropTitle(plain))
  }

  @Test
  fun numberedHeadingsAreDroppedAndTitled() {
    val text = "# Cuộc họp\n1. Các ý chính\n- A\n3. Việc cần làm\n- y\n4. Câu hỏi còn mở\n- z"
    assertEquals(
      "1. Các ý chính\n- A\n4. Câu hỏi còn mở\n- z",
      SummaryGroups.dropGroups(text.substringAfter("\n"), drop),
    )
    assertEquals(
      "1. Các ý chính\n- A",
      SummaryGroups.dropTitle("# Cuộc họp kỹ thuật\n**Cuộc họp**\n1. Các ý chính\n- A"),
    )
    assertEquals("2) Chủ đề:\nA", SummaryGroups.dropTitle("**Cuộc họp kỹ thuật**\n2) Chủ đề:\nA"))
  }
}
