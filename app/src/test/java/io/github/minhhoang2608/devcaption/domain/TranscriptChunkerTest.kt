package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TranscriptChunkerTest {
  @Test
  fun emptyGivesNoParts() {
    assertTrue(TranscriptChunker.split(emptyList()).isEmpty())
    assertTrue(TranscriptChunker.split(listOf("  ")).isEmpty())
  }

  @Test
  fun smallTranscriptIsOnePart() {
    assertEquals(listOf("A: x\nB: y"), TranscriptChunker.split(listOf("A: x", "B: y"), 100))
  }

  @Test
  fun splitsAtLineBoundaries() {
    val lines = listOf("a".repeat(30), "b".repeat(30), "c".repeat(30))
    assertEquals(lines, TranscriptChunker.split(lines, 10))
    assertEquals(listOf(lines[0] + "\n" + lines[1], lines[2]), TranscriptChunker.split(lines, 16))
  }

  @Test
  fun overlongLineIsCut() {
    assertEquals(
      listOf("a".repeat(40), "a".repeat(20)),
      TranscriptChunker.split(listOf("a".repeat(60)), 10),
    )
  }

  @Test fun lineFormat() = assertEquals("An: hi", TranscriptChunker.line("An", " hi "))
}
