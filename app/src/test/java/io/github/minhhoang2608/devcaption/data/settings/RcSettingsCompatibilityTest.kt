package io.github.minhhoang2608.devcaption.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import io.github.minhhoang2608.devcaption.data.secure.AndroidKeyStore
import io.github.minhhoang2608.devcaption.data.secure.SoftwareAesGcmCipher
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.domain.ThemeMode
import io.github.minhhoang2608.devcaption.domain.VisionAiConsent
import java.io.File
import java.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

/**
 * Guards upgrades from v1.0.0-rc.7: every DataStore entry it writes is read with the same name,
 * type and value. The names are spelled out here on purpose, so renaming a key fails the test.
 */
class RcSettingsCompatibilityTest {
  @TempDir lateinit var dir: File

  /** Opens the file, runs [block] and closes it again, like one process. */
  private fun session(block: suspend (DataStore<Preferences>) -> Unit) = runBlocking {
    val scope = CoroutineScope(Dispatchers.IO + Job())
    block(PreferenceDataStoreFactory.create(scope = scope) { File(dir, "rc.preferences_pb") })
    (scope.coroutineContext[Job])!!.cancelAndJoin()
  }

  private fun MutablePreferences.putRc7Settings() {
    this[stringPreferencesKey("models")] = "a:free\nb:free"
    this[intPreferencesKey("caption_vi_sp")] = 26
    this[intPreferencesKey("daily_cap")] = 500
    this[booleanPreferencesKey("offline_only")] = true
    this[booleanPreferencesKey("keep_terms")] = false
    this[stringPreferencesKey("speech_source")] = "SONIOX"
    this[stringPreferencesKey("text_engine")] = "MLKIT"
    this[booleanPreferencesKey("show_latency")] = true
    this[stringPreferencesKey("vision_ai_consent")] = "ALLOWED"
    this[stringPreferencesKey("vision_model")] = "v1:free"
    this[stringPreferencesKey("vision_backup_model")] = "v2:free"
  }

  private val expected =
    AppSettings(
      models = listOf("a:free", "b:free"),
      captionSizeViSp = 26,
      dailyCap = 500,
      offlineOnly = true,
      keepTerms = false,
      speechSource = SpeechSource.SONIOX,
      textEngine = TextEngine.MLKIT,
      showLatency = true,
      visionAiConsent = VisionAiConsent.ALLOWED,
      visionModels = listOf("v1:free", "v2:free"),
      // Added after rc.7: an upgraded install keeps the 18/min limit on.
      perMinuteLimit = true,
      // Added after rc.7, so an upgraded install gets the default.
      themeMode = ThemeMode.AUTO,
    )

  @Test
  fun settingsWrittenByRc7AreRead() {
    session { ds -> ds.edit { it.putRc7Settings() } }
    session { ds -> assertEquals(expected, DataStoreSettingsRepository(ds).settings.first()) }
  }

  @Test
  fun currentCodeWritesTheRc7Entries() {
    var rc7 = emptyMap<String, Any>()
    session { ds ->
      rc7 = ds.edit { it.putRc7Settings() }.byName()
      ds.edit { it.clear() }
      DataStoreSettingsRepository(ds).run {
        setModels(expected.models)
        setCaptionSizeViSp(expected.captionSizeViSp)
        setDailyCap(expected.dailyCap)
        setOfflineOnly(expected.offlineOnly)
        setKeepTerms(expected.keepTerms)
        setSpeechSource(expected.speechSource)
        setTextEngine(expected.textEngine)
        setShowLatency(expected.showLatency)
        setVisionAiConsent(expected.visionAiConsent)
        setVisionModel(expected.visionModel)
        setVisionBackupModel(expected.visionBackupModel)
      }
      // "vision_models" is newer than rc.7; the two old vision keys are still kept in sync.
      assertEquals(rc7, ds.data.first().byName() - "vision_models")
    }
  }

  @Test
  fun glossarySeedAndUnavailableModelsWrittenByRc7AreRead() {
    session { ds ->
      ds.edit {
        it[intPreferencesKey("glossary_seed_version")] = 3
        it[booleanPreferencesKey("glossary_seeded")] = true
        it[stringSetPreferencesKey("unavailable_models")] = setOf("gone:free")
      }
    }
    session { ds ->
      assertEquals(3, DataStoreSeedFlag(ds).seededVersion())
      assertEquals(setOf("gone:free"), DataStoreModelAvailability(ds).unavailable.first())
    }
  }

  @Test
  fun apiKeysWrittenByRc7AreRead() {
    val cipher = SoftwareAesGcmCipher()
    val names = listOf("openrouter", "deepgram", "soniox")
    session { ds ->
      ds.edit {
        for (name in names) {
          val sealed = cipher.encrypt("fake-$name".toByteArray())
          it[stringPreferencesKey("key_${name}_iv")] = Base64.getEncoder().encodeToString(sealed.iv)
          it[stringPreferencesKey("key_${name}_ct")] =
            Base64.getEncoder().encodeToString(sealed.ciphertext)
        }
      }
    }
    session { ds ->
      val store = AndroidKeyStore(ds, cipher)
      assertEquals(names.map { "fake-$it" }, KeyService.entries.map { store.read(it) })
    }
  }

  private fun Preferences.byName(): Map<String, Any> = asMap().mapKeys { it.key.name }
}
