package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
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
    assertEquals(true, s.perMinuteLimit)
    assertEquals(TextEngine.OPENROUTER, s.textEngine)
    assertEquals(listOf("nvidia/nemotron-3.5-lightning:free"), s.models)
    assertEquals(16..32, AppSettings.CAPTION_SIZE_RANGE)
  }

  @Test
  fun englishSizeIsSeventyPercentOfVietnameseRoundedHalfUp() {
    assertEquals(11, enCaptionSizeFor(16))
    assertEquals(14, enCaptionSizeFor(20))
    assertEquals(22, enCaptionSizeFor(32))
    assertEquals(18, AppSettings(captionSizeViSp = 25).captionSizeEnSp)
  }

  @Test
  fun defaultThemeModeIsAuto() {
    org.junit.jupiter.api.Assertions.assertEquals(ThemeMode.AUTO, AppSettings().themeMode)
  }

  @Test
  fun defaultSpeechSourceIsAuto() {
    assertEquals(SpeechSource.AUTO, AppSettings().speechSource)
  }

  @Test
  fun emptyModelListIsRejected() {
    org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException::class.java) {
      AppSettings(models = emptyList())
    }
  }

  @Test
  fun visionDefaults() {
    val s = AppSettings()
    assertEquals(VisionAiConsent.UNSET, s.visionAiConsent)
    assertEquals("google/gemma-4-31b-it:free", s.visionModel)
    assertEquals("nvidia/nemotron-3.5-super-vl:free", s.visionBackupModel)
    val b = AppSettings.DEFAULT_VISION_BACKUP_MODEL
    assertTrue(b.endsWith(":free"))
    assertNotEquals(AppSettings.DEFAULT_VISION_MODEL.substringBefore('/'), b.substringBefore('/'))
    assertFalse(b in AppSettings.OLD_VISION_BACKUP_MODELS)
  }

  @Test
  fun visionBackupMustDifferFromMain() {
    org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException::class.java) {
      AppSettings(visionModels = listOf("a", "a"))
    }
    AppSettings(visionModels = listOf("a"))
  }
}
