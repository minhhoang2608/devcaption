package io.github.minhhoang2608.devcaption.data.fake

import app.cash.turbine.test
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class FakeSettingsRepositoryTest {
  @Test
  fun emitsInitialThenUpdates() = runTest {
    val r = FakeSettingsRepository()
    r.settings.test {
      assertEquals(AppSettings(), awaitItem())
      r.setDefaultModel("a:free")
      assertEquals("a:free", awaitItem().defaultModel)
      r.setFallbackModels(listOf("b:free"))
      assertEquals(listOf("b:free"), awaitItem().fallbackModels)
      r.setOfflineOnly(true)
      assertEquals(true, awaitItem().offlineOnly)
      r.setDailyCap(50)
      assertEquals(50, awaitItem().dailyCap)
      r.setCaptionSizeViSp(24)
      assertEquals(24, awaitItem().captionSizeViSp)
    }
  }

  @Test
  fun keepTermsDefaultsToTrueAndCanBeChanged() = runTest {
    val r = FakeSettingsRepository()
    r.settings.test {
      assertEquals(true, awaitItem().keepTerms)
      r.setKeepTerms(false)
      assertEquals(false, awaitItem().keepTerms)
    }
  }

  @Test
  fun captionSizeClamped() = runTest {
    val r = FakeSettingsRepository()
    r.setCaptionSizeViSp(100)
    r.settings.test {
      val s = awaitItem()
      assertEquals(32, s.captionSizeViSp)
      assertEquals(22, s.captionSizeEnSp)
    }
  }

  @Test
  fun dailyCapZeroThrows() = runTest {
    val r = FakeSettingsRepository()
    assertThrows(IllegalArgumentException::class.java) {
      kotlinx.coroutines.runBlocking { r.setDailyCap(0) }
    }
  }

  @Test
  fun setSpeechSourceEmitsToCollectors() = runTest {
    val r = FakeSettingsRepository()
    r.settings.test {
      assertEquals(SpeechSource.AUTO, awaitItem().speechSource)
      r.setSpeechSource(SpeechSource.SONIOX)
      assertEquals(SpeechSource.SONIOX, awaitItem().speechSource)
      r.setSpeechSource(SpeechSource.DEEPGRAM)
      assertEquals(SpeechSource.DEEPGRAM, awaitItem().speechSource)
    }
  }
}
