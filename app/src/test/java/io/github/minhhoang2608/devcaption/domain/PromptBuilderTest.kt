package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PromptBuilderTest {
  private fun system(d: Direction, keep: Boolean, g: List<String> = emptyList()) =
    PromptBuilder.text(d, keep, g, "x").system

  @Test
  fun directionLines() {
    assertTrue("Dịch từ tiếng Anh sang tiếng Việt." in system(Direction.EN_VI, true))
    assertTrue("Dịch từ tiếng Việt sang tiếng Anh." in system(Direction.VI_EN, true))
  }

  @Test
  fun keepTermsRule() {
    assertTrue("2. Giữ tiếng Anh các thuật ngữ" in system(Direction.EN_VI, true))
    assertTrue("2. Dịch các thuật ngữ" in system(Direction.EN_VI, false))
  }

  @Test
  fun glossaryRule() {
    assertTrue("3. Bắt buộc theo bảng thuật ngữ: (không có)\n4." in system(Direction.EN_VI, true))
    val s = system(Direction.EN_VI, true, listOf("- a → b", "- c → giữ nguyên"))
    assertTrue("3. Bắt buộc theo bảng thuật ngữ:\n- a → b\n- c → giữ nguyên\n4." in s)
  }

  @Test
  fun noTrailingNewlineAndUserUnchanged() {
    val p = PromptBuilder.text(Direction.EN_VI, true, emptyList(), "  hi ⟦0⟧\n")
    assertFalse(p.system.endsWith("\n"))
    assertEquals("  hi ⟦0⟧\n", p.user)
    assertEquals(0.2, p.temperature)
  }

  private fun pairs(n: Int) = (1..n).map { ContextPair("e$it", "v$it") }

  @Test
  fun liveContextLinesOldestFirst() {
    val p = PromptBuilder.live(Direction.EN_VI, true, emptyList(), pairs(3), "x")
    assertTrue(
      p.system.endsWith(
        "Ngữ cảnh 3 câu trước:\n- e1 → v1\n- e2 → v2\n- e3 → v3\n" +
          "Dịch ngắn gọn, giữ ý, không thêm thông tin."
      )
    )
  }

  @Test
  fun liveUsesOnlyLastThree() {
    val s = PromptBuilder.live(Direction.EN_VI, true, emptyList(), pairs(5), "x").system
    assertFalse("e1 →" in s || "e2 →" in s)
    assertTrue("- e3 → v3\n- e4 → v4\n- e5 → v5\n" in s)
  }

  @Test
  fun liveNoContextSaysChuaCo() {
    val s = PromptBuilder.live(Direction.EN_VI, true, emptyList(), emptyList(), "x").system
    assertTrue(
      s.endsWith("Ngữ cảnh 3 câu trước:\n- (chưa có)\nDịch ngắn gọn, giữ ý, không thêm thông tin.")
    )
  }

  @Test
  fun liveSharesTextRules() {
    for (keep in listOf(true, false)) for (g in listOf(emptyList(), listOf("- a → b"))) {
      val t = PromptBuilder.text(Direction.EN_VI, keep, g, "m")
      val l = PromptBuilder.live(Direction.EN_VI, keep, g, pairs(1), "m")
      assertTrue(l.system.startsWith(t.system + "\n"))
      assertEquals("m", l.user)
      assertEquals(0.2, l.temperature)
    }
  }
}
