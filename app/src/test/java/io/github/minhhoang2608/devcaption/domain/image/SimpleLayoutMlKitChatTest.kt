package io.github.minhhoang2608.devcaption.domain.image

import org.junit.Assert.assertEquals
import org.junit.Test

/** Chat headers with tight ML Kit boxes (short on rows without descenders). Ticket #619. */
class SimpleLayoutMlKitChatTest {
  private fun box(text: String, left: Int, top: Int, height: Int, width: Int = text.length * 18) =
    RecognizedLine(0, text, TextBox(left, top, left + width, top + height))

  /** Title, then three messages: Alex/09:16 split, Sam/09:17 split, "Alex 09:18" joined. */
  private fun chat(timeTopShift: Int = 0, timeHeightShift: Int = 0): List<RecognizedLine> {
    val l = mutableListOf<RecognizedLine>()
    l += box("Team Chat", 40, 40, 36)
    fun header(name: String, time: String, top: Int) {
      l += box(name, 40, top, 27)
      l += box(time, 160, top + timeTopShift, 27 + timeHeightShift)
    }
    header("Alex", "09:16", 150)
    l += box("Deploy failed on staging", 40, 206, 36, 500)
    l += box("Please check the logs", 40, 256, 36, 450)
    header("Sam", "09:17", 366)
    l += box("Looking into it now", 40, 422, 36, 430)
    l += box("Alex 09:18", 40, 538, 27, 220)
    l += box("Thanks, much appreciated", 40, 594, 36, 520)
    return l
  }

  private fun check(input: List<RecognizedLine>) {
    val indexed = input.mapIndexed { i, x -> x.copy(index = i + 1) }
    val blocks = SimpleLayout.build(indexed)
    assertEquals(
      listOf(BlockType.PARAGRAPH, BlockType.MESSAGE, BlockType.MESSAGE, BlockType.MESSAGE),
      blocks.map { it.type },
    )
    assertEquals(listOf("Alex", "Sam", "Alex"), blocks.drop(1).map { it.message?.sender })
    assertEquals(
      listOf(
        "Deploy failed on staging Please check the logs",
        "Looking into it now",
        "Thanks, much appreciated",
      ),
      blocks.drop(1).map { it.text.replace("\n", " ") },
    )
    val used =
      blocks.flatMap { b ->
        b.lines.map { it.index } +
          listOfNotNull(b.message?.senderLine?.index, b.message?.timeLine?.index).distinct()
      }
    assertEquals(indexed.size, used.toSet().size)
  }

  @Test fun splitAndJoinedHeaders_giveTitleAndThreeMessages() = check(chat())

  @Test fun nameAndTimeBoxesOffByFewPixels_sameResult() = check(chat(-3, 4))

  @Test fun timeBoxLowerAndShorter_sameResult() = check(chat(3, -4))

  @Test
  fun mlKitOrder_namesFirstThenTimes_sameResult() {
    val c = chat()
    val names = c.filter { it.text in setOf("Alex", "Sam") }
    val times = c.filter { it.text in setOf("09:16", "09:17") }
    check(names + times + c.filterNot { it in names || it in times })
  }

  @Test fun mlKitOrder_reversed_sameResult() = check(chat().reversed())

  @Test
  fun blogPageWithShortHeading_staysParagraphs() {
    val l =
      listOf(
        box("Setup 09:30", 40, 100, 27, 220),
        box("Install the tool first", 40, 260, 36, 450),
        box("Then run the build", 40, 420, 36, 400),
      )
    val blocks = SimpleLayout.build(l.mapIndexed { i, x -> x.copy(index = i + 1) })
    assertEquals(true, blocks.none { it.type == BlockType.MESSAGE })
  }
}
