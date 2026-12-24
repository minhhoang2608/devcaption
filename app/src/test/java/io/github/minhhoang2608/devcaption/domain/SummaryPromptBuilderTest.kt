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
}
