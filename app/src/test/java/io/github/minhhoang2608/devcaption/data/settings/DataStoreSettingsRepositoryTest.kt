package io.github.minhhoang2608.devcaption.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import io.github.minhhoang2608.devcaption.domain.TextEngine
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
}

// cancel() alone does not wait: DataStore releases its file only once the Job completes.
private suspend fun CoroutineScope.shutdown() = coroutineContext[Job]!!.cancelAndJoin()
