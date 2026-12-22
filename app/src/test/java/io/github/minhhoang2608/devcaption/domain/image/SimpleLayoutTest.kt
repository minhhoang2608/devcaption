package io.github.minhhoang2608.devcaption.domain.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SimpleLayoutTest {
  private fun line(text: String, top: Int, left: Int = 10, index: Int = 0) =
    RecognizedLine(index, text, TextBox(left, top, left + 300, top + 20))

  private val expired = line("Your session has expired.", 100)
  private val signIn = line("Sign in again to continue.", 124)
  private val code = line("ERR_SESSION_401", 200)

  @Test
  fun smallGapLinesFormOneParagraph_largeGapStartsNewBlock() {
    val blocks = SimpleLayout.build(listOf(expired, signIn, code))
    assertEquals(2, blocks.size)
    assertEquals(BlockType.PARAGRAPH, blocks[0].type)
    assertEquals(
      listOf("Your session has expired.", "Sign in again to continue."),
      blocks[0].lines.map { it.text },
    )
    assertEquals("ERR_SESSION_401", blocks[1].text)
  }

  @Test
  fun largeGapSplitsPlainParagraphs() {
    val blocks = SimpleLayout.build(listOf(line("Hello there.", 100), line("Another one.", 170)))
    assertEquals(2, blocks.size)
  }

  @Test
  fun misalignedLeftEdgeStartsNewBlock() {
    val blocks =
      SimpleLayout.build(listOf(line("Hello there.", 100), line("Indented far.", 124, left = 200)))
    assertEquals(2, blocks.size)
  }

  @Test
  fun shuffledInputGivesReadingOrder() {
    val sorted = SimpleLayout.build(listOf(expired, signIn, code))
    assertEquals(sorted, SimpleLayout.build(listOf(code, signIn, expired)))
    assertEquals(sorted, SimpleLayout.build(listOf(signIn, code, expired)))
    assertEquals(listOf(1, 2, 3), sorted.flatMap { b -> b.lines.map { it.index } })
  }

  @Test
  fun sameRowOrderedLeftToRight() {
    val right = line("Cancel", 100, left = 400)
    val left = line("Save", 102, left = 10)
    val blocks = SimpleLayout.build(listOf(right, left))
    assertEquals(listOf("Save", "Cancel"), blocks.map { it.text })
    assertEquals(2, blocks.size)
  }

  @Test
  fun codeOnlyLineIsFlaggedCodeAndKeptByteForByte() {
    val block = SimpleLayout.build(listOf(expired, signIn, code))[1]
    assertEquals(BlockType.CODE, block.type)
    assertEquals(1, block.lines.size)
    assertEquals("ERR_SESSION_401", block.lines[0].text)
  }

  @Test
  fun codeLineNeverMergesWithNeighbours() {
    val blocks =
      SimpleLayout.build(
        listOf(line("Run this:", 100), line("ERR_SESSION_401", 122), line("Then retry.", 144))
      )
    assertEquals(3, blocks.size)
    assertEquals(
      listOf(BlockType.PARAGRAPH, BlockType.CODE, BlockType.PARAGRAPH),
      blocks.map { it.type },
    )
  }

  @Test
  fun proseWithInlineIdentifierIsNotCode() {
    val blocks = SimpleLayout.build(listOf(line("Call fetchUser() again", 100)))
    assertEquals(BlockType.PARAGRAPH, blocks.single().type)
  }

  @Test
  fun overlappingBoxesMerge() {
    val blocks =
      SimpleLayout.build(listOf(line("First line here.", 100), line("Second line here.", 112)))
    assertEquals(1, blocks.size)
  }

  @Test
  fun emptyInputReturnsEmptyList() {
    assertTrue(SimpleLayout.build(emptyList()).isEmpty())
  }

  @Test
  fun blankLinesAreIgnored() {
    assertTrue(SimpleLayout.build(listOf(line("   ", 100))).isEmpty())
  }
}
