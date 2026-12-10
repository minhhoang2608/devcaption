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
}
