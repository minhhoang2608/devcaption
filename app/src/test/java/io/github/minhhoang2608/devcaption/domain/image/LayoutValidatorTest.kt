package io.github.minhhoang2608.devcaption.domain.image

import io.github.minhhoang2608.devcaption.data.fake.LayoutFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutValidatorTest {
  private fun line(i: Int, t: String = "text $i") = RecognizedLine(i, t, TextBox(0, i, 10, i + 1))

  private val lines = (1..6).map { line(it) }

  private fun parse(json: String, l: List<RecognizedLine> = lines) = LayoutParser.parse(json, l)!!

  private fun flat(blocks: List<ImageBlock>) =
    blocks
      .flatMap { b ->
        listOfNotNull(b.message?.senderLine) + b.lines + listOfNotNull(b.message?.timeLine)
      }
      .map { it.index }

  @Test
  fun textComesFromRecognizedLinesAndLeftOutLinesAreInsertedByPosition() {
    val blocks =
      parse(
        """{"blocks":[{"type":"paragraph","text":"invented","lines":[2,1]},
          {"type":"paragraph","text":"edited","lines":[5]}]}"""
      )
    assertEquals(
      listOf("text 1\ntext 2", "text 3", "text 4", "text 5", "text 6"),
      blocks.map { it.text },
    )
    assertEquals(lines.map { it.index }, flat(blocks))
  }

  @Test
  fun leftOutLineBeforeFirstBlockGoesToTheStart() {
    val blocks = parse("""{"blocks":[{"type":"paragraph","lines":[3,4,5,6]}]}""")
    assertEquals(
      listOf("text 1", "text 2", "text 3\ntext 4\ntext 5\ntext 6"),
      blocks.map { it.text },
    )
  }

  @Test
  fun unknownTypeAndBadLineNumbersAreIgnored() {
    val blocks =
      parse(
        """{"blocks":[{"type":"sidebar","lines":[1]},
          {"type":"paragraph","lines":[0,99,"3",2,2]},
          {"type":"heading","lines":[2,4]}]}"""
      )
    assertEquals(
      listOf("text 1", "text 2", "text 3", "text 4", "text 5", "text 6"),
      blocks.map { it.text },
    )
    assertEquals(BlockType.PARAGRAPH, blocks[1].type)
    assertEquals(BlockType.HEADING, blocks[3].type)
  }

  @Test
  fun duplicatedLineKeepsFirstUse() {
    val blocks =
      parse("""{"blocks":[{"type":"heading","lines":[1]},{"type":"paragraph","lines":[1,2]}]}""")
    assertEquals(BlockType.HEADING, blocks[0].type)
    assertEquals(listOf(1), blocks[0].lines.map { it.index })
    assertEquals(listOf(2), blocks[1].lines.map { it.index })
    assertEquals(lines.map { it.index }, flat(blocks))
  }

  @Test
  fun senderLineAlreadyUsedIsNotReused() {
    val blocks =
      parse(
        """{"blocks":[{"type":"paragraph","lines":[1]},
          {"type":"message","sender_line":1,"lines":[2]}]}"""
      )
    val message = blocks.first { it.type == BlockType.MESSAGE }
    assertNull(message.message!!.senderLine)
    assertEquals(lines.map { it.index }, flat(blocks))
  }

  @Test
  fun chatSendersShareNamesAndAnonymousOnesAreLettered() {
    val blocks = parse(LayoutFixtures.CHAT_REPLY, LayoutFixtures.CHAT_LINES)
    val messages = blocks.map { it.message!! }
    assertEquals(listOf("Minh", "Tôi", "Minh", "Người A"), messages.map { it.sender })
    assertEquals(MessageSide.RIGHT, messages[1].side)
    assertEquals(3, messages[0].timeLine!!.index)
    assertEquals(
      listOf("Is the build green?", "Yes, deploy it.", "Done.", "Any news?"),
      blocks.map { it.text },
    )
    assertEquals(LayoutFixtures.CHAT_LINES.map { it.index }, flat(blocks).sorted())
  }

  private fun senders(json: String) = parse(json).mapNotNull { it.message?.sender }

  @Test
  fun lettersOnBothSidesGiveNguoiAOnLeftAndToiOnRight() {
    val json =
      """{"blocks":[{"type":"message","side":"left","sender":"A","lines":[1]},
        {"type":"message","side":"right","sender":"B","lines":[2]}]}"""
    assertEquals(listOf("Người A", "Tôi"), senders(json))
  }

  @Test
  fun rightSideWithoutAnyKeyIsToi() {
    val json = """{"blocks":[{"type":"message","side":"right","lines":[1]}]}"""
    assertEquals(listOf("Tôi"), senders(json))
  }

  @Test
  fun rightSideDoesNotConsumeALetter() {
    val json =
      """{"blocks":[{"type":"message","side":"left","sender":"A","lines":[1]},
        {"type":"message","side":"right","sender":"B","lines":[2]},
        {"type":"message","side":"left","sender":"C","lines":[3]},
        {"type":"message","side":"left","sender":"A","lines":[4]}]}"""
    assertEquals(listOf("Người A", "Tôi", "Người B", "Người A"), senders(json))
  }

  @Test
  fun rightSideWithReadableNameKeepsIt() {
    val json =
      """{"blocks":[{"type":"message","side":"right","sender":"B","sender_line":1,"lines":[2]},
        {"type":"message","side":"right","sender":"B","lines":[3]}]}"""
    assertEquals(listOf("text 1", "text 1"), senders(json))
  }

  @Test
  fun copyTextLabelsOwnMessagesToi() {
    val json =
      """{"blocks":[{"type":"message","side":"left","sender":"A","lines":[1]},
        {"type":"message","side":"right","sender":"B","lines":[2]}]}"""
    val text =
      parse(json)
        .filter { it.message != null }
        .joinToString("\n") { "${it.message!!.sender}: ${it.text}" }
    assertTrue(text.contains("Tôi: text 2"))
    assertTrue(text.contains("Người A: text 1"))
  }

  @Test
  fun twoAnonymousKeysGetStableLetters() {
    val blocks =
      parse(
        """{"blocks":[{"type":"message","sender":"X","lines":[1]},
          {"type":"message","sender":"Y","lines":[2]},
          {"type":"message","sender":"X","lines":[3]}]}"""
      )
    assertEquals(
      listOf("Người A", "Người B", "Người A"),
      blocks.take(3).map { it.message!!.sender },
    )
  }

  @Test
  fun blogBlocksCarryTheirAttributes() {
    val blocks = parse(LayoutFixtures.BLOG_REPLY, LayoutFixtures.BLOG_LINES)
    assertEquals(listOf(1, 2, 3), blocks.take(3).map { it.level })
    assertEquals(
      listOf("•", "2."),
      blocks.filter { it.type == BlockType.LIST_ITEM }.map { it.marker },
    )
    val cells = blocks.filter { it.type == BlockType.TABLE_CELL }.map { it.cell }
    assertEquals(listOf(TableCell(0, 0, 0), TableCell(0, 0, 1)), cells)
    val code = blocks.single { it.type == BlockType.CODE }
    assertTrue(!code.translatable)
    assertTrue(blocks.filter { it !== code }.all { it.translatable })
  }

  @Test
  fun markerNotInTextIsDropped() {
    val blocks = parse("""{"blocks":[{"type":"list_item","marker":"-","lines":[1]}]}""")
    assertNull(blocks[0].marker)
  }

  @Test
  fun tableCellWithoutPositionBecomesParagraph() {
    val blocks = parse("""{"blocks":[{"type":"table_cell","table":1,"lines":[1]}]}""")
    assertEquals(BlockType.PARAGRAPH, blocks[0].type)
    assertNull(blocks[0].cell)
  }
}
