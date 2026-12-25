package io.github.minhhoang2608.devcaption.domain.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatDetectorTest {
  private fun line(text: String, top: Int, left: Int = 10, width: Int = 300) =
    RecognizedLine(0, text, TextBox(left, top, left + width, top + 20))

  private fun detect(vararg lines: RecognizedLine): ChatDetection {
    val input = lines.mapIndexed { i, l -> l.copy(index = i + 1) }
    val result = ChatDetector.detect(input)
    val seen =
      result.messages.flatMap { m ->
        listOfNotNull(
          m.header?.nameLine?.let { input[it] },
          m.header?.timeLine?.takeIf { it != m.header.nameLine }?.let { input[it] },
        ) + m.body
      } + result.leftovers + result.ignored
    assertEquals(input.map { it.text }.sorted(), seen.map { it.text }.sorted())
    return result
  }

  private val twoMessages =
    arrayOf(
      line("Lan 10:02 AM", 100),
      line("Hi team", 124),
      line("Minh 10:05 AM", 200),
      line("Pushed the fix", 224),
    )

  private fun assertTwoLeft(r: ChatDetection) {
    assertEquals(2, r.messages.size)
    assertEquals(listOf("Lan", "Minh"), r.messages.map { it.header?.name })
    assertEquals(listOf("10:02 AM", "10:05 AM"), r.messages.map { it.header?.time })
    assertEquals(listOf("Hi team", "Pushed the fix"), r.messages.map { it.body.single().text })
    assertTrue(r.messages.all { it.side == MessageSide.LEFT })
    assertTrue(r.leftovers.isEmpty())
  }

  @Test
  fun namedHeadersOnOneLine_giveTwoLeftMessages() {
    assertTwoLeft(detect(*twoMessages))
  }

  @Test
  fun nameAndTimeAsTwoLinesOnOneRow_equalOneLineCase() {
    val r =
      detect(
        line("Lan", 100, width = 40),
        line("10:02 AM", 100, left = 60, width = 80),
        line("Hi team", 124),
        line("Minh", 200, width = 40),
        line("10:05 AM", 200, left = 60, width = 80),
        line("Pushed the fix", 224),
      )
    assertTwoLeft(r)
    assertEquals(0, r.messages[0].header?.nameLine)
    assertEquals(1, r.messages[0].header?.timeLine)
  }

  @Test
  fun nameTooFarFromTime_isNotHeader() {
    val r = detect(line("Lan", 100, width = 40), line("10:02 AM", 100, left = 250, width = 60))
    assertTrue(r.messages.none { it.header != null })
  }

  @Test
  fun fiveWordName_isNotHeader() {
    val r = detect(line("One two three four five 10:02 AM", 100), line("Hi", 124))
    assertTrue(r.messages.none { it.header != null })
  }

  @Test
  fun centredDateLine_isLeftoverInReadingPosition() {
    val r =
      detect(
        line("Lan 10:02 AM", 100),
        line("Hi team", 124),
        line("Hôm nay 09:12", 200, left = 110, width = 100),
        line("Minh 10:05 AM", 300),
        line("Pushed the fix", 324),
      )
    assertEquals(listOf("Hôm nay 09:12"), r.leftovers.map { it.text })
    assertEquals(2, r.messages.size)
  }

  @Test
  fun unnamedLines_leftAndRightEdges_giveSides() {
    val r =
      detect(line("Left one", 100, width = 150), line("Right one", 200, left = 160, width = 150))
    assertEquals(listOf(MessageSide.LEFT, MessageSide.RIGHT), r.messages.map { it.side })
    assertTrue(r.messages.all { it.header == null })
  }

  @Test
  fun centredText_isLeftover() {
    val r =
      detect(
        line("Left one", 100, width = 150),
        line("Middle text", 200, left = 85, width = 140),
        line("Right one", 300, left = 160, width = 150),
      )
    assertEquals(listOf("Middle text"), r.leftovers.map { it.text })
  }

  @Test
  fun multiColumnRow_isLeftover() {
    val r =
      detect(
        line("09:41", 10, width = 50),
        line("100%", 10, left = 260, width = 50),
        line("Hello there", 100, width = 150),
      )
    assertEquals(listOf("09:41", "100%"), r.leftovers.map { it.text })
    assertEquals(1, r.messages.size)
  }

  @Test
  fun shortLoneOk_isMessage() {
    val r = detect(line("OK", 100, width = 30), line("Right", 200, left = 250, width = 60))
    assertEquals(listOf(MessageSide.LEFT, MessageSide.RIGHT), r.messages.map { it.side })
  }

  @Test
  fun timeOnlyLineNearerToMessageAbove_belongsToIt() {
    val r = detect(line("Hi team", 100), line("10:02", 122, width = 60), line("Later text", 200))
    assertEquals("10:02", r.messages[0].header?.time)
    assertNull(r.messages[0].header?.name)
    assertEquals(listOf("Hi team"), r.messages[0].body.map { it.text })
  }

  @Test
  fun avatarInitialsOnRow_areLeftoverAndNotInMargin() {
    val r =
      detect(
        line("LN", 100, left = 10, width = 20),
        line("Lan 10:02 AM", 100, left = 50, width = 200),
        line("Hi team", 124, left = 50, width = 200),
        line("MP", 200, left = 10, width = 20),
        line("Minh 10:05 AM", 200, left = 50, width = 200),
        line("Pushed", 224, left = 50, width = 200),
      )
    assertEquals(listOf("LN", "MP"), r.leftovers.map { it.text })
    assertEquals(listOf("Lan", "Minh"), r.messages.map { it.header?.name })
    assertTrue(r.messages.all { it.side == MessageSide.LEFT })
  }

  private val standaloneAvatars =
    arrayOf(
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

  @Test
  fun standaloneAvatarBetweenHeaderAndBody_isIgnored_threeMessages() {
    val r = detect(*standaloneAvatars)
    // The title is a headerless message here; ChatLayout drops it as a paragraph.
    assertNull(r.messages.first().header)
    assertEquals("# backend-alerts", r.messages.first().body.single().text)
    val chat = r.copy(messages = r.messages.drop(1))
    assertEquals(listOf("alice", "bob", "alice"), chat.messages.map { it.header?.name })
    assertEquals(listOf("10:42", "10:43", "10:45"), chat.messages.map { it.header?.time })
    assertEquals(
      listOf("deploy failed", "retrying now", "fixed it"),
      chat.messages.map { it.body.single().text },
    )
    assertTrue(chat.messages.all { it.side == MessageSide.LEFT })
    assertEquals(listOf("A", "B", "A"), r.ignored.map { it.text })
    assertTrue(r.leftovers.isEmpty())
  }

  @Test
  fun loneInitialsNotBetweenTimeRowAndMessage_stayLeftover() {
    val r =
      detect(
        *twoMessages,
        line("OK", 148, left = 50, width = 16),
        line("Lan 10:09 AM", 400),
        line("Later", 424),
      )
    assertTrue(r.ignored.isEmpty())
    val shown = r.messages.flatMap { m -> m.body.map { it.text } } + r.leftovers.map { it.text }
    assertTrue("OK" in shown)
  }

  @Test
  fun codeOnlyLineUnderMessage_staysOutOfBody() {
    val r = detect(line("Lan 10:02 AM", 100), line("Got this", 124), line("ERR_SESSION_401", 148))
    assertEquals(listOf("Got this"), r.messages.single().body.map { it.text })
    assertEquals(listOf("ERR_SESSION_401"), r.leftovers.map { it.text })
  }

  @Test
  fun emptyInput_isEmpty() {
    val r = ChatDetector.detect(emptyList())
    assertTrue(r.messages.isEmpty() && r.leftovers.isEmpty())
  }
}
