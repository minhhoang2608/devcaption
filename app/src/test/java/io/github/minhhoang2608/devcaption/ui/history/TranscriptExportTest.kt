package io.github.minhhoang2608.devcaption.ui.history

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TranscriptExportTest {
  @Test
  fun plainTitle() = assertEquals("Sprint-planning.md", exportFileName("Sprint planning", "md"))

  @Test
  fun forbiddenCharsRemoved() {
    val name = exportFileName("a/b:c\nd*e", "txt")
    assertTrue(name.none { it in "/\\:*?\"<>|\n" })
    assertTrue(name.endsWith(".txt"))
  }

  @Test
  fun vietnameseKept() = assertEquals("Họp-triển-khai.md", exportFileName("Họp triển khai", "md"))

  @Test
  fun blankFallsBack() {
    assertEquals("devcaption-transcript.txt", exportFileName("   ", "txt"))
    assertEquals("devcaption-transcript.md", exportFileName("///", "md"))
  }

  @Test
  fun longTitleTruncated() = assertEquals(60 + 3, exportFileName("x".repeat(200), "md").length)
}
