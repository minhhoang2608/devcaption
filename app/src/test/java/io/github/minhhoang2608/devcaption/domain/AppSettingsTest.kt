package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AppSettingsTest {
  @Test
  fun defaults() {
    val s = AppSettings()
    assertEquals(20, s.captionSizeViSp)
    assertEquals(14, s.captionSizeEnSp)
    assertEquals(1000, s.dailyCap)
    assertEquals(false, s.offlineOnly)
    assertEquals(true, s.keepTerms)
    assertTrue(s.fallbackModels.isEmpty())
    assertEquals(16..32, AppSettings.CAPTION_SIZE_RANGE)
  }
}
