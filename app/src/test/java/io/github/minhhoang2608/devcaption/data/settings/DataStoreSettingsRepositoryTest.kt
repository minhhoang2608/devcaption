package io.github.minhhoang2608.devcaption.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.domain.VisionAiConsent
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DataStoreSettingsRepositoryTest {
  @TempDir lateinit var dir: File

  private fun open(): Pair<DataStoreSettingsRepository, CoroutineScope> {
    val scope = CoroutineScope(Dispatchers.IO + Job())
    val ds = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "s.preferences_pb") }
    return DataStoreSettingsRepository(ds) to scope
  }

  @Test
  fun emptyFileGivesDefaults() = runBlocking {
    val (repo, scope) = open()
    assertEquals(AppSettings(), repo.settings.first())
    scope.shutdown()
  }

  @Test
  fun keepTermsDefaultsToTrueAndSurvivesNewInstance() = runBlocking {
    val (repo, scope) = open()
    assertEquals(true, repo.settings.first().keepTerms)
    repo.setKeepTerms(false)
    scope.shutdown()
    val (repo2, scope2) = open()
    assertEquals(false, repo2.settings.first().keepTerms)
    scope2.shutdown()
  }

  @Test
  fun perMinuteLimitDefaultsOnAndSurvivesRestart() = runBlocking {
    val (repo, scope) = open()
    assertEquals(true, repo.settings.first().perMinuteLimit)
    repo.setPerMinuteLimit(false)
    scope.shutdown()
    val (repo2, scope2) = open()
    assertEquals(false, repo2.settings.first().perMinuteLimit)
    repo2.setPerMinuteLimit(true)
    assertEquals(true, repo2.settings.first().perMinuteLimit)
    scope2.shutdown()
  }

  @Test
  fun perMinuteLimitIsOnWhenKeyIsMissingButOtherKeysExist() = runBlocking {
    val (repo, scope) = open()
    repo.setDailyCap(500)
    assertEquals(true, repo.settings.first().perMinuteLimit)
    scope.shutdown()
  }

  @Test
  fun valuesSurviveNewInstance() = runBlocking {
    val (repo, scope) = open()
    repo.setModels(listOf("x/y:free", "b/b", "a/a", "c/c"))
    repo.setCaptionSizeViSp(24)
    repo.setDailyCap(500)
    repo.setOfflineOnly(true)
    scope.shutdown()
    val (repo2, scope2) = open()
    assertEquals(
      AppSettings(listOf("x/y:free", "b/b", "a/a", "c/c"), 24, 500, true),
      repo2.settings.first(),
    )
    repo2.setModels(emptyList())
    assertEquals(4, repo2.settings.first().models.size)
    scope2.shutdown()
  }

  @Test
  fun sizesAreClampedAndCapRejected() = runBlocking {
    val (repo, scope) = open()
    repo.setCaptionSizeViSp(10)
    assertEquals(16, repo.settings.first().captionSizeViSp)
    repo.setCaptionSizeViSp(24)
    assertEquals(24, repo.settings.first().captionSizeViSp)
    repo.setCaptionSizeViSp(40)
    assertEquals(32, repo.settings.first().captionSizeViSp)
    repo.setDailyCap(7)
    for (bad in listOf(0, -5)) {
      assertThrows(IllegalArgumentException::class.java) { runBlocking { repo.setDailyCap(bad) } }
    }
    assertEquals(7, repo.settings.first().dailyCap)
    repo.setDailyCap(1)
    assertEquals(1, repo.settings.first().dailyCap)
    scope.shutdown()
  }

  @Test
  fun speechSourceDefaultsToAuto() = runBlocking {
    val (repo, scope) = open()
    assertEquals(SpeechSource.AUTO, repo.settings.first().speechSource)
    scope.shutdown()
  }

  @Test
  fun speechSourceSurvivesRecreate() = runBlocking {
    for (source in listOf(SpeechSource.SONIOX, SpeechSource.DEEPGRAM)) {
      val (repo, scope) = open()
      repo.setSpeechSource(source)
      scope.shutdown()
      val (repo2, scope2) = open()
      assertEquals(source, repo2.settings.first().speechSource)
      scope2.shutdown()
    }
  }

  @Test
  fun textEngineDefaultsToOpenRouterAndSurvivesNewInstance() = runBlocking {
    val (repo, scope) = open()
    assertEquals(TextEngine.OPENROUTER, repo.settings.first().textEngine)
    repo.setTextEngine(TextEngine.MLKIT)
    scope.shutdown()
    val (repo2, scope2) = open()
    assertEquals(TextEngine.MLKIT, repo2.settings.first().textEngine)
    scope2.shutdown()
  }

  @Test
  fun unknownTextEngineFallsBackToOpenRouter() = runBlocking {
    val scope = CoroutineScope(Dispatchers.IO + Job())
    val ds = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "s.preferences_pb") }
    ds.edit { it[androidx.datastore.preferences.core.stringPreferencesKey("text_engine")] = "FOO" }
    assertEquals(TextEngine.OPENROUTER, DataStoreSettingsRepository(ds).settings.first().textEngine)
    scope.shutdown()
  }

  @Test
  fun unknownSpeechSourceFallsBackToAuto() = runBlocking {
    val scope = CoroutineScope(Dispatchers.IO + Job())
    val ds = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "s.preferences_pb") }
    ds.edit {
      it[androidx.datastore.preferences.core.stringPreferencesKey("speech_source")] = "FOO"
    }
    assertEquals(SpeechSource.AUTO, DataStoreSettingsRepository(ds).settings.first().speechSource)
    scope.shutdown()
  }

  private val oldDefault = androidx.datastore.preferences.core.stringPreferencesKey("default_model")
  private val oldFallbacks =
    androidx.datastore.preferences.core.stringPreferencesKey("fallback_models")

  private fun seed(default: String?, fallbacks: String?) = runBlocking {
    val scope = CoroutineScope(Dispatchers.IO + Job())
    val ds = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "s.preferences_pb") }
    ds.edit {
      default?.let { v -> it[oldDefault] = v }
      fallbacks?.let { v -> it[oldFallbacks] = v }
    }
    scope.shutdown()
  }

  private fun seedVision(main: String?, backup: String?) = runBlocking {
    val scope = CoroutineScope(Dispatchers.IO + Job())
    val ds = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "s.preferences_pb") }
    ds.edit {
      main?.let { v ->
        it[androidx.datastore.preferences.core.stringPreferencesKey("vision_model")] = v
      }
      backup?.let { v ->
        it[androidx.datastore.preferences.core.stringPreferencesKey("vision_backup_model")] = v
      }
    }
    scope.shutdown()
  }

  private val oldBackup = "mistralai/mistral-small-3.1-24b-instruct:free"

  @Test
  fun untouchedOldVisionBackupBecomesNewDefault() = runBlocking {
    seedVision(AppSettings.DEFAULT_VISION_MODEL, oldBackup)
    val (repo, scope) = open()
    assertEquals(AppSettings.DEFAULT_VISION_BACKUP_MODEL, repo.settings.first().visionBackupModel)
    repo.setVisionModel(AppSettings.DEFAULT_VISION_MODEL)
    assertEquals(AppSettings.DEFAULT_VISION_BACKUP_MODEL, repo.settings.first().visionBackupModel)
    scope.shutdown()
  }

  @Test
  fun oldBackupWithoutStoredMainBecomesNewDefault() = runBlocking {
    seedVision(null, oldBackup)
    val (repo, scope) = open()
    assertEquals(AppSettings.DEFAULT_VISION_BACKUP_MODEL, repo.settings.first().visionBackupModel)
    scope.shutdown()
  }

  @Test
  fun changedVisionListsAreNotOverwritten() = runBlocking {
    seedVision("x/y:free", oldBackup)
    val (repo, scope) = open()
    assertEquals(oldBackup, repo.settings.first().visionBackupModel)
    scope.shutdown()
    java.io.File(dir, "s.preferences_pb").delete()
    seedVision(AppSettings.DEFAULT_VISION_MODEL, "c/d:free")
    val (repo2, scope2) = open()
    assertEquals("c/d:free", repo2.settings.first().visionBackupModel)
    scope2.shutdown()
    java.io.File(dir, "s.preferences_pb").delete()
    seedVision(AppSettings.DEFAULT_VISION_MODEL, "")
    val (repo3, scope3) = open()
    assertEquals(null, repo3.settings.first().visionBackupModel)
    scope3.shutdown()
  }

  @Test
  fun migratesOldKeys() = runBlocking {
    seed("A", "B\nA\nC")
    val (repo, scope) = open()
    assertEquals(listOf("A", "B", "C"), repo.settings.first().models)
    scope.shutdown()
  }

  @Test
  fun migratesWithOnlyFallbacksOrOnlyDefault() = runBlocking {
    seed(null, "B\nC")
    val (repo, scope) = open()
    assertEquals(listOf("B", "C"), repo.settings.first().models)
    scope.shutdown()
    java.io.File(dir, "s.preferences_pb").delete()
    seed("A", null)
    val (repo2, scope2) = open()
    assertEquals(listOf("A"), repo2.settings.first().models)
    scope2.shutdown()
  }

  @Test
  fun freshInstallGivesDefaultModel() = runBlocking {
    val (repo, scope) = open()
    assertEquals(listOf("nvidia/nemotron-3.5-lightning:free"), repo.settings.first().models)
    scope.shutdown()
  }

  @Test
  fun aSavedListWithTheOldDefaultIsKeptWhenTheDefaultChanges() = runBlocking {
    val (repo, scope) = open()
    repo.setModels(listOf("meta-llama/llama-3.3-70b-instruct:free"))
    scope.shutdown()
    val (repo2, scope2) = open()
    assertEquals(listOf("meta-llama/llama-3.3-70b-instruct:free"), repo2.settings.first().models)
    scope2.shutdown()
  }

  @Test
  fun migrationPersistedAfterWrite() = runBlocking {
    seed("A", "B")
    val (repo, scope) = open()
    repo.addModel("C")
    scope.shutdown()
    val (repo2, scope2) = open()
    assertEquals(listOf("A", "B", "C"), repo2.settings.first().models)
    scope2.shutdown()
  }

  @Test
  fun addMoveRemovePersist() = runBlocking {
    val (repo, scope) = open()
    repo.setModels(listOf("a", "b"))
    repo.addModel("b")
    repo.addModel("c")
    assertEquals(true, repo.moveModel("c", true))
    assertEquals(false, repo.moveModel("a", true))
    assertEquals(true, repo.removeModel("a"))
    scope.shutdown()
    val (repo2, scope2) = open()
    assertEquals(listOf("c", "b"), repo2.settings.first().models)
    assertEquals(true, repo2.removeModel("b"))
    assertEquals(false, repo2.removeModel("c"))
    assertEquals(listOf("c"), repo2.settings.first().models)
    scope2.shutdown()
  }

  @Test
  fun showLatencyDefaultsToOffAndSurvivesNewInstance() = runBlocking {
    val (repo, scope) = open()
    assertEquals(false, repo.settings.first().showLatency)
    repo.setShowLatency(true)
    scope.shutdown()
    val (repo2, scope2) = open()
    assertEquals(true, repo2.settings.first().showLatency)
    scope2.shutdown()
  }

  @Test
  fun micDeniedDefaultsToFalseAndSurvivesNewInstance() = runBlocking {
    val (repo, scope) = open()
    assertEquals(false, repo.settings.first().micDenied)
    repo.setMicDenied(true)
    scope.shutdown()
    val (repo2, scope2) = open()
    assertEquals(true, repo2.settings.first().micDenied)
    scope2.shutdown()
  }

  @Test
  fun visionDefaultsAndConsentRoundTrip() = runBlocking {
    val (repo, scope) = open()
    val d = repo.settings.first()
    assertEquals(VisionAiConsent.UNSET, d.visionAiConsent)
    assertEquals("google/gemma-4-31b-it:free", d.visionModel)
    assertEquals(AppSettings.DEFAULT_VISION_BACKUP_MODEL, d.visionBackupModel)
    for (c in VisionAiConsent.entries) {
      repo.setVisionAiConsent(c)
      assertEquals(c, repo.settings.first().visionAiConsent)
    }
    scope.shutdown()
  }

  @Test
  fun visionModelsSurviveNewInstanceAndClearedBackupIsNull() = runBlocking {
    val (repo, scope) = open()
    repo.setVisionAiConsent(VisionAiConsent.ALLOWED)
    repo.setVisionModel("a/b:free")
    assertEquals(true, repo.setVisionBackupModel("c/d:free"))
    scope.shutdown()
    val (repo2, scope2) = open()
    val s = repo2.settings.first()
    assertEquals(VisionAiConsent.ALLOWED, s.visionAiConsent)
    assertEquals("a/b:free", s.visionModel)
    assertEquals("c/d:free", s.visionBackupModel)
    assertEquals(true, repo2.setVisionBackupModel(null))
    scope2.shutdown()
    val (repo3, scope3) = open()
    assertEquals(null, repo3.settings.first().visionBackupModel)
    scope3.shutdown()
  }

  @Test
  fun visionBackupEqualToMainIsRejectedAndMainEqualToBackupSwaps() = runBlocking {
    val (repo, scope) = open()
    assertEquals(false, repo.setVisionBackupModel(AppSettings.DEFAULT_VISION_MODEL))
    assertEquals(AppSettings.DEFAULT_VISION_BACKUP_MODEL, repo.settings.first().visionBackupModel)
    repo.setVisionModel(AppSettings.DEFAULT_VISION_BACKUP_MODEL)
    val s = repo.settings.first()
    assertEquals(AppSettings.DEFAULT_VISION_BACKUP_MODEL, s.visionModel)
    assertEquals(AppSettings.DEFAULT_VISION_MODEL, s.visionBackupModel)
    repo.setVisionModel("  ")
    assertEquals(AppSettings.DEFAULT_VISION_BACKUP_MODEL, repo.settings.first().visionModel)
    scope.shutdown()
  }

  @Test
  fun visionListKeepsOrderLimitAndOldKeysAcrossRestart() = runBlocking {
    val (repo, scope) = open()
    val first = repo.settings.first().visionModels
    assertEquals(true, repo.addVisionModel("c:free"))
    assertEquals(false, repo.addVisionModel("c:free"))
    assertEquals(true, repo.addVisionModel("d:free"))
    assertEquals(true, repo.addVisionModel("e:free"))
    assertEquals(false, repo.addVisionModel("f:free"))
    assertEquals(true, repo.moveVisionModel("e:free", up = true))
    scope.shutdown()
    val (repo2, scope2) = open()
    assertEquals(first + listOf("c:free", "e:free", "d:free"), repo2.settings.first().visionModels)
    assertEquals(true, repo2.removeVisionModel("e:free"))
    assertEquals(first + listOf("c:free", "d:free"), repo2.settings.first().visionModels)
    scope2.shutdown()
  }

  @Test
  fun oldTwoVisionKeysMigrateInTheSameOrder() = runBlocking {
    seedVision("x:free", "y:free")
    val (repo, scope) = open()
    assertEquals(listOf("x:free", "y:free"), repo.settings.first().visionModels)
    assertEquals(true, repo.addVisionModel("z:free"))
    assertEquals(listOf("x:free", "y:free", "z:free"), repo.settings.first().visionModels)
    scope.shutdown()
  }

  @Test
  fun unknownStoredConsentReadsAsUnset() = runBlocking {
    val scope = CoroutineScope(Dispatchers.IO + Job())
    val ds = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "s.preferences_pb") }
    ds.edit { it[stringPreferencesKey("vision_ai_consent")] = "MAYBE" }
    assertEquals(
      VisionAiConsent.UNSET,
      DataStoreSettingsRepository(ds).settings.first().visionAiConsent,
    )
    scope.shutdown()
  }
}

// cancel() alone does not wait: DataStore releases its file only once the Job completes.
private suspend fun CoroutineScope.shutdown() = coroutineContext[Job]!!.cancelAndJoin()
