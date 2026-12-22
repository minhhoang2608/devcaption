package io.github.minhhoang2608.devcaption.domain.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SimpleLayoutChatTest {
  private fun line(text: String, top: Int, left: Int = 10, width: Int = 300, height: Int = 20) =
    RecognizedLine(0, text, TextBox(left, top, left + width, top + height))

  /** Every recognised line must show up exactly once across blocks, sender lines and times. */
  private fun assertEveryLineOnce(input: List<RecognizedLine>, blocks: List<ImageBlock>) {
    val indexes =
      blocks.flatMap { b ->
        b.lines.map { it.index } +
          listOfNotNull(b.message?.senderLine?.index, b.message?.timeLine?.index).distinct()
      }
    assertEquals(indexes.size, indexes.toSet().size)
    assertEquals((1..input.size).toSet(), indexes.toSet())
  }

  private fun build(vararg lines: RecognizedLine): List<ImageBlock> {
    val blocks = SimpleLayout.build(lines.toList())
    assertEveryLineOnce(lines.toList(), blocks)
    return blocks
  }

  @Test
  fun slackNamedHeaders_giveTwoMessagesWithSendersAndTimes() {
    val blocks =
      build(
        line("# backend", 40),
        line("Lan 10:02 AM", 100),
        line("Hi team", 124),
        line("Minh 10:05 AM", 200),
        line("Pushed the fix", 224),
      )
    assertEquals(
      listOf(BlockType.PARAGRAPH, BlockType.MESSAGE, BlockType.MESSAGE),
      blocks.map { it.type },
    )
    assertEquals(listOf("Lan", "Minh"), blocks.drop(1).map { it.message?.sender })
    assertEquals(listOf("10:02 AM", "10:05 AM"), blocks.drop(1).map { it.message?.timeLine?.text })
    assertEquals(listOf("Hi team", "Pushed the fix"), blocks.drop(1).map { it.text })
  }

  @Test
  fun separateNameAndTimeLines_mapOneToOne() {
    val blocks =
      build(
        line("Lan", 100, width = 40),
        line("10:02 AM", 100, left = 60, width = 80),
        line("Hi team", 124),
        line("Minh", 200, width = 40),
        line("10:05 AM", 200, left = 60, width = 80),
        line("Pushed the fix", 224),
      )
    assertEquals(listOf("Lan", "Minh"), blocks.map { it.message?.sender })
    assertEquals("Lan", blocks[0].message?.senderLine?.text)
    assertEquals("10:05 AM", blocks[1].message?.timeLine?.text)
  }

  @Test
  fun unnamedAlternatingSides_giveNguoiAAndToi() {
    val blocks =
      build(
        line("Did the build pass", 100, left = 10, width = 200),
        line("Yes it is green now", 160, left = 150, width = 200),
        line("Great, merging it", 220, left = 10, width = 200),
        line("Thanks a lot", 280, left = 150, width = 200),
      )
    assertTrue(blocks.all { it.type == BlockType.MESSAGE })
    assertEquals(listOf("Người A", "Tôi", "Người A", "Tôi"), blocks.map { it.message?.sender })
    assertEquals(
      listOf(MessageSide.LEFT, MessageSide.RIGHT, MessageSide.LEFT, MessageSide.RIGHT),
      blocks.map { it.message?.side },
    )
  }

  @Test
  fun unheadedMessageAfterNamedOne_inheritsSenderOnSameSide() {
    val blocks =
      build(
        line("Lan 10:02 AM", 100),
        line("Hi team", 124),
        line("Minh 10:05 AM", 200),
        line("Pushed the fix", 224),
        line("Please review", 300),
      )
    assertEquals(listOf("Lan", "Minh", "Minh"), blocks.map { it.message?.sender })
  }

  @Test
  fun blogPage_staysParagraphs() {
    val input =
      arrayOf(
        line("How we cut build time", 40, height = 40),
        line("We moved the cache to a shared disk", 120),
        line("and the pipeline got faster.", 144),
        line("Next we tuned the tests.", 220),
      )
    val blocks = build(*input)
    assertTrue(blocks.none { it.type == BlockType.MESSAGE })
    val ordered = input.mapIndexed { i, l -> l.copy(index = i + 1) }
    assertEquals(SimpleLayout.paragraphs(ordered, SimpleLayout.Stats.of(ordered)), blocks)
  }

  @Test
  fun singleMessage_staysParagraphs() {
    val blocks = build(line("Lan 10:02 AM", 100), line("Hi team", 124))
    assertTrue(blocks.none { it.type == BlockType.MESSAGE })
  }

  @Test
  fun shortUnnamedExchange_staysParagraphs() {
    val blocks =
      build(
        line("Hello there", 100, left = 10, width = 200),
        line("Hi", 160, left = 150, width = 200),
      )
    assertTrue(blocks.none { it.type == BlockType.MESSAGE })
  }

  @Test
  fun tableRows_stayParagraphs() {
    val blocks =
      build(
        line("Name", 100, left = 10, width = 80),
        line("Status", 100, left = 150, width = 80),
        line("api", 160, left = 10, width = 80),
        line("up", 160, left = 150, width = 80),
      )
    assertTrue(blocks.none { it.type == BlockType.MESSAGE })
  }

  @Test
  fun codeOnlyLineInChat_isCodeBlock() {
    val blocks =
      build(
        line("Lan 10:02 AM", 100),
        line("Run this", 124),
        line("npm run build", 160),
        line("Minh 10:05 AM", 220),
        line("Done", 244),
      )
    assertEquals(
      listOf(BlockType.MESSAGE, BlockType.CODE, BlockType.MESSAGE),
      blocks.map { it.type },
    )
    assertEquals("npm run build", blocks[1].text)
  }

  @Test
  fun inlineIdentifierInMessage_staysInMessageText() {
    val blocks =
      build(
        line("Lan 10:02 AM", 100),
        line("Call fooBar() before start", 124),
        line("Minh 10:05 AM", 200),
        line("Ok", 224),
      )
    assertEquals("Call fooBar() before start", blocks[0].text)
    assertEquals(BlockType.MESSAGE, blocks[0].type)
  }
}
