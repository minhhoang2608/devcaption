package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SummaryPromptBuilderTest {
  @Test
  fun partPromptHasTheRulesAndGlossary() {
    val p = SummaryPromptBuilder.part("An: hi ⟦0⟧", listOf("- deploy → triển khai"))
    for (needle in
      listOf("Chủ đề", "Quyết định", "Việc cần làm", "Câu hỏi còn mở", "⟦số⟧", "không đoán")) {
      assertTrue(p.system.contains(needle), needle)
    }
    assertTrue(p.system.contains("- deploy → triển khai"))
    assertEquals("An: hi ⟦0⟧", p.user)
    assertFalse(p.system.contains("phần 1/"))
  }

  @Test
  fun partOfManyNamesItsPosition() {
    assertTrue(SummaryPromptBuilder.part("x", emptyList(), 1, 3).system.contains("phần 2/3"))
  }

  @Test
  fun combineListsThePartSummaries() {
    val p = SummaryPromptBuilder.combine(listOf("một", "hai"), emptyList())
    assertTrue(p.user.contains("Phần 1:\nmột") && p.user.contains("Phần 2:\nhai"))
  }

  @Test
  fun placeholderRuleOnlyWhenTheTextHasPlaceholders() {
    assertFalse(SummaryPromptBuilder.part("An: hi", emptyList()).system.contains("⟦"))
    assertTrue(SummaryPromptBuilder.part("An: ⟦0⟧", emptyList()).system.contains("⟦số⟧"))
    assertFalse(SummaryPromptBuilder.combine(listOf("a"), emptyList()).system.contains("⟦"))
    assertTrue(SummaryPromptBuilder.combine(listOf("⟦0⟧"), emptyList()).system.contains("⟦số⟧"))
  }

  @Test
  fun newInstructionsArePresentInPartAndCombine() {
    for (p in
      listOf(
        SummaryPromptBuilder.part("x", emptyList()),
        SummaryPromptBuilder.combine(listOf("x"), emptyList()),
      )) {
      assertTrue(p.system.contains("Bỏ hẳn nhóm không có nội dung"))
      assertTrue(p.system.contains("thật sự đã thống nhất hoặc giao cho ai đó"))
      assertTrue(p.system.contains("miễn phí, trả phí"))
      assertTrue(p.system.contains("không bỏ sót"))
      assertTrue(p.system.contains("ngắn nhưng phải đầy đủ"))
      assertTrue(p.system.contains("mới giải thích phần đầu"))
      assertTrue(p.system.contains("không bao giờ đánh vần"))
    }
  }

  @Test
  fun oneSpeakerLeavesOutDecisionsAndTasks() {
    for (p in
      listOf(
        SummaryPromptBuilder.part("x", emptyList(), speakerCount = 1),
        SummaryPromptBuilder.combine(listOf("x"), emptyList(), speakerCount = 1),
      )) {
      assertFalse(p.system.contains("- Quyết định đã chốt"))
      assertFalse(p.system.contains("- Việc cần làm (ai làm"))
      assertTrue(p.system.contains("mẹo và lời khuyên đưa vào nhóm Các ý chính"))
    }
  }

  @Test
  fun twoSpeakersKeepDecisionsAndTasks() {
    val p = SummaryPromptBuilder.part("x", emptyList(), speakerCount = 2)
    assertTrue(p.system.contains("- Quyết định đã chốt"))
    assertTrue(p.system.contains("- Việc cần làm (ai làm"))
    assertTrue(p.system.contains("thật sự đã thống nhất hoặc giao cho ai đó"))
  }

  @Test
  fun completenessAndNoTitleRulesArePresent() {
    val p = SummaryPromptBuilder.part("x", emptyList())
    assertTrue(p.system.contains("từ đầu đến cuối"))
    assertTrue(p.system.contains("mỗi lần đổi chủ đề"))
    assertTrue(p.system.contains("ngay trên dòng của ý chính"))
    assertTrue(p.system.contains("không thêm tiêu đề nào ở trên"))
  }

  @Test
  fun targetPointsFollowTheDuration() {
    assertEquals(3..6, SummaryPromptBuilder.targetPoints(60))
    assertEquals(5..8, SummaryPromptBuilder.targetPoints(180))
    assertEquals(10..20, SummaryPromptBuilder.targetPoints(720))
    assertEquals(20..40, SummaryPromptBuilder.targetPoints(7200))
    val p = SummaryPromptBuilder.part("x", emptyList(), targetPoints = 10..20)
    assertTrue(p.system.contains("khoảng 10–20 ý"))
  }
}
