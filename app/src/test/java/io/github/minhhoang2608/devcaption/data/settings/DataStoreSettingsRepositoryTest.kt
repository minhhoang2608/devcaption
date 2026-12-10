package io.github.minhhoang2608.devcaption.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.SpeechSource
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
    repo.setDefaultModel("x/y:free")
    repo.setFallbackModels(listOf("b/b", "a/a", "c/c"))
    repo.setCaptionSizeViSp(24)
    repo.setDailyCap(500)
    repo.setOfflineOnly(true)
    scope.shutdown()
    val (repo2, scope2) = open()
    assertEquals(
      AppSettings("x/y:free", listOf("b/b", "a/a", "c/c"), 24, 500, true),
      repo2.settings.first(),
    )
    repo2.setFallbackModels(emptyList())
    assertEquals(emptyList<String>(), repo2.settings.first().fallbackModels)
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
  fun unknownSpeechSourceFallsBackToAuto() = runBlocking {
    val scope = CoroutineScope(Dispatchers.IO + Job())
    val ds = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "s.preferences_pb") }
    ds.edit {
      it[androidx.datastore.preferences.core.stringPreferencesKey("speech_source")] = "FOO"
    }
    assertEquals(SpeechSource.AUTO, DataStoreSettingsRepository(ds).settings.first().speechSource)
    scope.shutdown()
  }
}

// cancel() alone does not wait: DataStore releases its file only once the Job completes.
private suspend fun CoroutineScope.shutdown() = coroutineContext[Job]!!.cancelAndJoin()
