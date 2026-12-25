package io.github.minhhoang2608.devcaption.data.fake

import app.cash.turbine.test
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import io.github.minhhoang2608.devcaption.domain.VisionAiConsent
import kotlinx.coroutines.flow.first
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
      r.addModel("a:free")
      assertEquals(listOf(AppSettings.DEFAULT_MODEL, "a:free"), awaitItem().models)
      r.setOfflineOnly(true)
      assertEquals(true, awaitItem().offlineOnly)
      r.setPerMinuteLimit(false)
      assertEquals(false, awaitItem().perMinuteLimit)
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

  @Test
  fun modelListOperations() = runTest {
    val r = FakeSettingsRepository(AppSettings(models = listOf("a", "b", "c")))
    r.addModel("d")
    r.addModel("a")
    assertEquals(listOf("a", "b", "c", "d"), r.settings.first().models)
    assertEquals(true, r.moveModel("c", true))
    assertEquals(false, r.moveModel("a", true))
    assertEquals(listOf("a", "c", "b", "d"), r.settings.first().models)
    assertEquals(true, r.removeModel("a"))
    assertEquals(false, r.removeModel("zz"))
    r.setModels(listOf("x"))
    assertEquals(false, r.removeModel("x"))
    r.setModels(emptyList())
    assertEquals(listOf("x"), r.settings.first().models)
  }

  @Test
  fun visionSettings() = runTest {
    val r = FakeSettingsRepository()
    assertEquals(VisionAiConsent.UNSET, r.settings.first().visionAiConsent)
    r.setVisionAiConsent(VisionAiConsent.DENIED)
    assertEquals(VisionAiConsent.DENIED, r.settings.first().visionAiConsent)
    assertEquals(false, r.setVisionBackupModel(AppSettings.DEFAULT_VISION_MODEL))
    r.setVisionModel(AppSettings.DEFAULT_VISION_BACKUP_MODEL)
    assertEquals(AppSettings.DEFAULT_VISION_MODEL, r.settings.first().visionBackupModel)
    assertEquals(true, r.setVisionBackupModel(null))
    assertEquals(null, r.settings.first().visionBackupModel)
    r.setVisionModel("")
    assertEquals(AppSettings.DEFAULT_VISION_BACKUP_MODEL, r.settings.first().visionModel)
  }

  @Test
  fun visionListAddKeepsEarlierModelsAndStopsAtFive() = runTest {
    val r = FakeSettingsRepository()
    val first = r.settings.first().visionModels
    assertEquals(true, r.addVisionModel("c:free"))
    assertEquals(first + "c:free", r.settings.first().visionModels)
    assertEquals(false, r.addVisionModel("c:free"))
    assertEquals(true, r.addVisionModel("d:free"))
    assertEquals(true, r.addVisionModel("e:free"))
    assertEquals(false, r.addVisionModel("f:free"))
    assertEquals(5, r.settings.first().visionModels.size)
  }

  @Test
  fun visionListMoveAndRemoveWithThreeModels() = runTest {
    val r = FakeSettingsRepository(AppSettings(visionModels = listOf("a", "b", "c")))
    assertEquals(true, r.moveVisionModel("c", up = true))
    assertEquals(listOf("a", "c", "b"), r.settings.first().visionModels)
    assertEquals(false, r.moveVisionModel("a", up = true))
    assertEquals(false, r.moveVisionModel("b", up = false))
    assertEquals(true, r.removeVisionModel("a"))
    assertEquals(listOf("c", "b"), r.settings.first().visionModels)
    assertEquals(true, r.removeVisionModel("b"))
    assertEquals(false, r.removeVisionModel("c"))
    assertEquals(listOf("c"), r.settings.first().visionModels)
  }
}
