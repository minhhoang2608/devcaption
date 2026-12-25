package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CjkGuardTest {
  @Test
  fun detectsHanKanaAndHangul() {
    for (s in listOf("chỉ提到 các", "これ", "カタ", "한국")) assertTrue(CjkGuard.foreign(s, ""), s)
  }

  @Test
  fun charactersInTheSourceAreNotForeign() {
    assertFalse(CjkGuard.foreign("Họp ở 东京", "go to 东京"))
    assertEquals("Họp ở 东京", CjkGuard.strip("Họp ở 东京", "go to 东京"))
  }

  @Test
  fun stripRemovesWordAndDoubleSpace() {
    assertEquals(
      "(chỉ các phiên bản chung như Opus, Sonnet, Haiku…)",
      CjkGuard.strip("(chỉ 提到 các phiên bản chung như Opus, Sonnet, Haiku…)", ""),
    )
    assertEquals("(chỉ các", CjkGuard.strip("(chỉ提到 các", "").replace("(chỉ ", "(chỉ "))
  }

  @Test
  fun vietnameseAndPlaceholdersUntouched() {
    val s = "Ưu tiên ⟦0⟧ đã được chốt"
    assertFalse(CjkGuard.foreign(s, ""))
    assertEquals(s, CjkGuard.strip(s, ""))
  }
}
