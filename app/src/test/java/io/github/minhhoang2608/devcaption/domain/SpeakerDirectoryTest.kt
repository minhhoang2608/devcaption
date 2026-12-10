package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeSpeakerDirectory
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SpeakerDirectoryTest {
  private val labels = SpeakerLabels("Người %d")

  private fun dir() = InMemorySpeakerDirectory(labels)

  @Test
  fun rename_sets_display_name_others_keep_default_label() {
    val d = dir()
    d.rename(0, "Sarah")
    assertEquals("Sarah", d.displayName(0))
    assertEquals("Người 2", d.displayName(1))
  }

  @Test
  fun blank_or_whitespace_rename_clears_name() {
    val d = dir()
    d.rename(0, "  ")
    assertEquals("Người 1", d.displayName(0))
    d.rename(0, "")
    assertEquals("Người 1", d.displayName(0))
    d.rename(0, "Sarah")
    d.rename(0, " \t")
    assertEquals("Người 1", d.displayName(0))
    assertTrue(d.speakers.value.isEmpty())
  }

  @Test
  fun rename_trims_name() {
    val d = dir()
    d.rename(0, "  Sarah ")
    assertEquals("Sarah", d.displayName(0))
  }

  @Test
  fun setMe_toggles_flag_and_keeps_name() {
    val d = dir()
    d.rename(1, "Minh")
    d.setMe(1, true)
    assertTrue(d.isMe(1))
    assertEquals("Minh", d.displayName(1))
    d.setMe(1, false)
    assertFalse(d.isMe(1))
    assertEquals("Minh", d.displayName(1))
  }

  @Test
  fun reset_clears_names_and_me_flags() {
    val d = dir()
    d.rename(0, "Sarah")
    d.setMe(1, true)
    d.reset()
    assertTrue(d.speakers.value.isEmpty())
    assertEquals("Người 1", d.displayName(0))
    assertFalse(d.isMe(1))
  }

  @Test
  fun fake_preset_has_speakers_0_and_1_unnamed() {
    val d = FakeSpeakerDirectory(labels)
    assertEquals(mapOf(0 to SpeakerInfo(), 1 to SpeakerInfo()), d.speakers.value)
    assertEquals("Người 1", d.displayName(0))
    assertFalse(d.isMe(0))
  }

  @Test
  fun fake_reset_returns_to_preset() {
    val d = FakeSpeakerDirectory(labels)
    d.rename(0, "Sarah")
    d.setMe(1, true)
    d.setMe(5, true)
    d.reset()
    assertEquals(mapOf(0 to SpeakerInfo(), 1 to SpeakerInfo()), d.speakers.value)
  }
}
