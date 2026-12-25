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
  fun slackWithStandaloneAvatars_givesThreeBubblesUnderTitle() {
    val input =
      listOf(
        line("# backend-alerts", 40, left = 50, width = 200),
        line("alice 10:42", 100, left = 50, width = 100),
        line("A", 112, left = 14, width = 16),
        line("deploy failed", 124, left = 50, width = 200),
        line("bob", 200, left = 50, width = 40),
        line("10:43", 200, left = 100, width = 50),
        line("B", 212, left = 14, width = 16),
        line("retrying now", 224, left = 50, width = 200),
        line("alice 10:45", 300, left = 50, width = 100),
        line("A", 312, left = 14, width = 16),
        line("fixed it", 324, left = 50, width = 200),
      )
    val blocks = SimpleLayout.build(input)
    assertEquals(
      listOf(BlockType.PARAGRAPH, BlockType.MESSAGE, BlockType.MESSAGE, BlockType.MESSAGE),
      blocks.map { it.type },
    )
    assertEquals("# backend-alerts", blocks[0].lines.single().text)
    assertEquals(listOf("alice", "bob", "alice"), blocks.drop(1).map { it.message?.sender })
    val shown = blocks.flatMap { b -> b.lines.map { it.text } }
    assertTrue("A" !in shown && "B" !in shown)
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

  private fun stackedInput() =
    arrayOf(
      line("# backend-alerts", 40, left = 50, width = 200),
      line("alice", 100),
      line("10:42", 122),
      line("Deploy failed on staging", 146),
      line("Checking the logs now", 168),
      line("bob", 240),
      line("10:43", 262),
      line("Rollback started", 286),
      line("It is done", 308),
      line("alice", 380),
      line("10:45", 402),
      line("Thanks, looks good", 426),
      line("Closing the alert", 448),
    )

  @Test
  fun stackedNameAndTime_giveThreeMessagesUnderTitle() {
    val blocks = build(*stackedInput())
    assertEquals(
      listOf(BlockType.PARAGRAPH, BlockType.MESSAGE, BlockType.MESSAGE, BlockType.MESSAGE),
      blocks.map { it.type },
    )
    val msgs = blocks.drop(1)
    assertEquals(listOf("alice", "bob", "alice"), msgs.map { it.message?.sender })
    assertEquals(listOf("alice", "bob", "alice"), msgs.map { it.message?.senderLine?.text })
    assertEquals(listOf("10:42", "10:43", "10:45"), msgs.map { it.message?.timeLine?.text })
    assertEquals("Deploy failed on staging", msgs[0].lines.first().text)
    assertEquals(2, msgs[0].lines.size)
  }

  @Test
  fun sameLineNameAndTime_giveSameResultAsStacked() {
    val blocks =
      build(
        line("# backend-alerts", 40, left = 50, width = 200),
        line("alice 10:42", 100),
        line("Deploy failed on staging", 124),
        line("Checking the logs now", 146),
        line("bob 10:43", 220),
        line("Rollback started", 244),
        line("It is done", 266),
        line("alice 10:45", 340),
        line("Thanks, looks good", 364),
        line("Closing the alert", 386),
      )
    val stacked = build(*stackedInput())
    assertEquals(stacked.map { it.type }, blocks.map { it.type })
    assertEquals(stacked.map { it.message?.sender }, blocks.map { it.message?.sender })
    assertEquals(
      stacked.map { b -> b.lines.map { it.text } },
      blocks.map { b -> b.lines.map { it.text } },
    )
  }

  @Test
  fun singleStackedMessage_staysParagraphs() {
    val blocks =
      build(line("alice", 100), line("10:42", 122), line("Hi team", 146), line("ok", 168))
    assertTrue(blocks.none { it.type == BlockType.MESSAGE })
  }

  @Test
  fun shortLineAboveTimeWithNoTextBelow_staysParagraphs() {
    val blocks = build(line("alice", 100), line("10:42", 122), line("Far below", 200))
    assertTrue(blocks.none { it.type == BlockType.MESSAGE })
  }

  @Test
  fun zaloTimeBelowMessage_belongsToMessageAbove() {
    val blocks =
      build(
        line("Did the build pass", 100, width = 200),
        line("10:42", 122, width = 60),
        line("Yes it is green now", 220, left = 150, width = 200),
        line("10:43", 242, left = 150, width = 60),
      )
    // The message text is never taken as a sender name (existing step-8 behaviour for the times).
    assertTrue(blocks.all { it.message?.senderLine == null })
    assertTrue(blocks.flatMap { b -> b.lines.map { it.text } }.contains("Did the build pass"))
  }

  @Test
  fun stackedLinesMisaligned_doNotFormHeader() {
    val blocks =
      build(
        line("alice", 100, width = 40),
        line("10:42", 122, left = 200, width = 60),
        line("Hi team", 146),
        line("bob", 220, width = 40),
        line("10:43", 242, left = 200, width = 60),
        line("Pushed the fix", 266),
      )
    assertTrue(blocks.none { it.message?.senderLine != null })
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
