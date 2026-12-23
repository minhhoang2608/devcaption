package io.github.minhhoang2608.devcaption.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.domain.SettingsRepository
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.domain.ThemeMode
import io.github.minhhoang2608.devcaption.domain.VisionAiConsent
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

abstract class ThemeModeContractTest {
  abstract fun repo(): SettingsRepository

  @Test
  fun freshRepoIsAuto() = runBlocking {
    val r = repo()
    assertEquals(ThemeMode.AUTO, r.settings.first().themeMode)
    assertEquals(ThemeMode.AUTO, r.themeModeNow())
  }

  @Test
  fun setLightAndDarkAreEmitted() = runBlocking {
    val r = repo()
    r.setThemeMode(ThemeMode.LIGHT)
    assertEquals(ThemeMode.LIGHT, r.settings.first().themeMode)
    assertEquals(ThemeMode.LIGHT, r.themeModeNow())
    r.setThemeMode(ThemeMode.DARK)
    assertEquals(ThemeMode.DARK, r.settings.first().themeMode)
    assertEquals(ThemeMode.DARK, r.themeModeNow())
    r.setThemeMode(ThemeMode.AUTO)
    assertEquals(ThemeMode.AUTO, r.themeModeNow())
  }

  @Test
  fun settingModeLeavesOtherFieldsUnchanged() = runBlocking {
    val r = repo()
    r.setDailyCap(77)
    r.setKeepTerms(false)
    val before = r.settings.first()
    r.setThemeMode(ThemeMode.DARK)
    assertEquals(before.copy(themeMode = ThemeMode.DARK), r.settings.first())
  }
}

class FakeThemeModeContractTest : ThemeModeContractTest() {
  override fun repo(): SettingsRepository = FakeSettingsRepository()
}

class DataStoreThemeModeContractTest : ThemeModeContractTest() {
  @TempDir lateinit var dir: File
  private val scopes = mutableListOf<CoroutineScope>()

  private fun open(): DataStoreSettingsRepository {
    val scope = CoroutineScope(Dispatchers.IO + Job())
    scopes += scope
    val ds = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "s.preferences_pb") }
    return DataStoreSettingsRepository(ds)
  }

  private suspend fun closeAll() {
    scopes.forEach { it.coroutineContext[Job]!!.cancelAndJoin() }
    scopes.clear()
  }

  override fun repo(): SettingsRepository = open()

  @AfterEach fun tearDown() = runBlocking { closeAll() }

  @Test
  fun upgradeFileWithoutKeyKeepsOtherSettings() = runBlocking {
    val scope = CoroutineScope(Dispatchers.IO + Job())
    val ds = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "s.preferences_pb") }
    ds.edit {
      it[stringPreferencesKey("models")] = "a/a\nb/b"
      it[intPreferencesKey("caption_vi_sp")] = 24
      it[intPreferencesKey("daily_cap")] = 500
      it[booleanPreferencesKey("offline_only")] = true
      it[booleanPreferencesKey("keep_terms")] = false
      it[stringPreferencesKey("speech_source")] = SpeechSource.AUTO.name
      it[stringPreferencesKey("text_engine")] = TextEngine.MLKIT.name
      it[booleanPreferencesKey("show_latency")] = true
      it[stringPreferencesKey("vision_ai_consent")] = VisionAiConsent.ALLOWED.name
    }
    scope.coroutineContext[Job]!!.cancelAndJoin()
    val s = open().settings.first()
    assertEquals(listOf("a/a", "b/b"), s.models)
    assertEquals(24, s.captionSizeViSp)
    assertEquals(500, s.dailyCap)
    assertEquals(true, s.offlineOnly)
    assertEquals(false, s.keepTerms)
    assertEquals(TextEngine.MLKIT, s.textEngine)
    assertEquals(true, s.showLatency)
    assertEquals(VisionAiConsent.ALLOWED, s.visionAiConsent)
    assertEquals(ThemeMode.AUTO, s.themeMode)
  }

  @Test
  fun themeModeSurvivesNewInstance() = runBlocking {
    open().setThemeMode(ThemeMode.DARK)
    closeAll()
    val r2 = open()
    assertEquals(ThemeMode.DARK, r2.settings.first().themeMode)
    r2.setThemeMode(ThemeMode.LIGHT)
    closeAll()
    assertEquals(ThemeMode.LIGHT, open().settings.first().themeMode)
  }

  @Test
  fun unknownStoredValueFallsBackToAuto() = runBlocking {
    for (bad in listOf("PURPLE", "")) {
      val scope = CoroutineScope(Dispatchers.IO + Job())
      val ds = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "s.preferences_pb") }
      ds.edit { it[stringPreferencesKey("theme_mode")] = bad }
      scope.coroutineContext[Job]!!.cancelAndJoin()
      val r = open()
      assertEquals(ThemeMode.AUTO, r.settings.first().themeMode)
      assertEquals(ThemeMode.AUTO, r.themeModeNow())
      closeAll()
    }
  }

  @Test
  fun themeModeNowReadsStoredValueSynchronously() {
    runBlocking { open().setThemeMode(ThemeMode.DARK) }
    runBlocking { closeAll() }
    assertEquals(ThemeMode.DARK, open().themeModeNow())
  }
}
