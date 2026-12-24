package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CleanKeyTest {
  @Test
  fun dropsInvisibleAndWhitespaceCharacters() {
    assertEquals("sk-or-v1-abc", cleanKey(" sk-or\u200B-v1\uFEFF-abc\u00A0\t\n"))
    assertEquals("", cleanKey("\u200B \n"))
  }

  @Test
  fun keepsAValidKeyByteForByte() {
    assertEquals("sk-or-v1-abc_DEF.123", cleanKey("sk-or-v1-abc_DEF.123"))
  }
}
