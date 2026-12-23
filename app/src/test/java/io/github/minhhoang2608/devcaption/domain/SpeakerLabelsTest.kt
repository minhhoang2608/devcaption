package io.github.minhhoang2608.devcaption.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class SpeakerLabelsTest {
  private val labels = SpeakerLabels("Người %d")

  @Test
  fun label_isOneBased() {
    assertEquals("Người 1", labels.label(0))
    assertEquals("Người 2", labels.label(1))
    assertEquals("Người 6", labels.label(5))
  }

  @Test
  fun paletteSlots_areDistinct_andWrapAfterSix() {
    assertNotEquals(SpeakerLabels.paletteSlot(0), SpeakerLabels.paletteSlot(1))
    assertEquals(6, (0..5).map { SpeakerLabels.paletteSlot(it) }.toSet().size)
    assertEquals(0, SpeakerLabels.paletteSlot(6))
  }

  @Test
  fun displayName_customBlankMeAndNull() {
    assertEquals("Sarah", labels.displayName(0, SpeakerInfo(name = " Sarah "), "Tôi"))
    assertEquals("Người 1", labels.displayName(0, SpeakerInfo(name = "  "), "Tôi"))
    assertEquals("Tôi", labels.displayName(1, SpeakerInfo(isMe = true), "Tôi"))
    assertEquals("Bob", labels.displayName(1, SpeakerInfo(name = "Bob", isMe = true), "Tôi"))
    assertEquals("Người 3", labels.displayName(2, null, "Tôi"))
  }

  @Test
  fun avatarText_isTheNumberOfAnUnnamedSpeaker_elseTheFirstLetter() {
    assertEquals("2", labels.avatarText(1, "Người 2"))
    assertEquals("12", labels.avatarText(11, "Người 12"))
    assertEquals("S", labels.avatarText(0, "sarah"))
    assertEquals("Đ", labels.avatarText(0, " đạt "))
    assertEquals("T", labels.avatarText(2, "Tôi"))
    assertEquals("1", labels.avatarText(0, " "))
  }
}
