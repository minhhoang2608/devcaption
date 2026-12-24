package io.github.minhhoang2608.devcaption.data.secure

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.minhhoang2608.devcaption.domain.KeyService
import java.io.File
import java.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class AndroidKeyStoreTest {
  @TempDir lateinit var dir: File

  private val key = "sk-or-v1-0123456789abcdef-abcd"
  private val cipher = SoftwareAesGcmCipher()

  private fun open(): Pair<DataStore<Preferences>, CoroutineScope> {
    val scope = CoroutineScope(Dispatchers.IO + Job())
    return PreferenceDataStoreFactory.create(scope = scope) { File(dir, "k.preferences_pb") } to
      scope
  }

  @Test
  fun roundTripSurvivesNewInstance() = runBlocking {
    val (ds1, scope1) = open()
    AndroidKeyStore(ds1, cipher).save(KeyService.OPENROUTER, key)
    scope1.shutdown()
    val (ds2, scope2) = open()
    val store = AndroidKeyStore(ds2, cipher)
    assertEquals(key, store.read(KeyService.OPENROUTER))
    assertTrue(store.hasKey(KeyService.OPENROUTER))
    assertNull(store.read(KeyService.DEEPGRAM))
    assertFalse(store.hasKey(KeyService.SONIOX))
    scope2.shutdown()
  }

  @Test
  fun fileDoesNotContainPlaintext() = runBlocking {
    val (ds, scope) = open()
    AndroidKeyStore(ds, cipher).save(KeyService.OPENROUTER, key)
    scope.shutdown()
    val bytes = File(dir, "k.preferences_pb").readBytes()
    val text = String(bytes, Charsets.ISO_8859_1)
    assertFalse(text.contains(key))
    assertFalse(text.contains(Base64.getEncoder().encodeToString(key.toByteArray())))
  }

  @Test
  fun deleteOverwriteAndIv() = runBlocking {
    val (ds, scope) = open()
    val store = AndroidKeyStore(ds, cipher)
    store.save(KeyService.DEEPGRAM, "first-key-1234")
    val iv1 = ds.data.first()[stringPreferencesKey("key_deepgram_iv")]
    store.save(KeyService.DEEPGRAM, "second-key-5678")
    val iv2 = ds.data.first()[stringPreferencesKey("key_deepgram_iv")]
    assertNotEquals(iv1, iv2)
    assertEquals("second-key-5678", store.read(KeyService.DEEPGRAM))
    store.delete(KeyService.DEEPGRAM)
    assertFalse(store.hasKey(KeyService.DEEPGRAM))
    assertNull(store.read(KeyService.DEEPGRAM))
    scope.shutdown()
  }

  @Test
  fun maskedAndNoLeaks() = runBlocking {
    val (ds, scope) = open()
    val store = AndroidKeyStore(ds, cipher)
    assertNull(store.masked(KeyService.OPENROUTER))
    store.save(KeyService.OPENROUTER, "  $key  ")
    assertEquals("sk-…abcd", store.masked(KeyService.OPENROUTER))
    assertFalse(store.toString().contains(key))
    val sealed = cipher.encrypt(key.toByteArray())
    assertFalse(sealed.toString().contains(key))
    val e =
      assertThrows(IllegalArgumentException::class.java) {
        runBlocking { store.save(KeyService.SONIOX, "  ") }
      }
    assertFalse(e.message.orEmpty().contains(key))
    scope.shutdown()
  }

  @Test
  fun sonioxKeySurvivesNewInstance() = runBlocking {
    val sx = "sx-0123456789abcdefwxyz"
    val (ds1, scope1) = open()
    AndroidKeyStore(ds1, cipher).save(KeyService.SONIOX, sx)
    scope1.shutdown()
    val (ds2, scope2) = open()
    val store = AndroidKeyStore(ds2, cipher)
    assertEquals(sx, store.read(KeyService.SONIOX))
    assertTrue(store.hasKey(KeyService.SONIOX))
    scope2.shutdown()
  }

  @Test
  fun sonioxFileHasNoPlaintext() = runBlocking {
    val sx = "sx-0123456789abcdefwxyz"
    val (ds, scope) = open()
    AndroidKeyStore(ds, cipher).save(KeyService.SONIOX, sx)
    scope.shutdown()
    val text = String(File(dir, "k.preferences_pb").readBytes(), Charsets.ISO_8859_1)
    assertFalse(text.contains(sx))
    assertFalse(text.contains(Base64.getEncoder().encodeToString(sx.toByteArray())))
  }

  @Test
  fun sonioxMaskedAndIndependent() = runBlocking {
    val (ds, scope) = open()
    val store = AndroidKeyStore(ds, cipher)
    store.save(KeyService.SONIOX, "abc-0123456789-wxyz")
    store.save(KeyService.OPENROUTER, key)
    assertEquals("abc…wxyz", store.masked(KeyService.SONIOX))
    store.delete(KeyService.OPENROUTER)
    assertTrue(store.hasKey(KeyService.SONIOX))
    assertEquals("abc…wxyz", store.masked(KeyService.SONIOX))
    scope.shutdown()
  }

  @Test
  fun tamperedCiphertextReadsAsNullAndRemovesEntry() = runBlocking {
    val (ds, scope) = open()
    val store = AndroidKeyStore(ds, cipher)
    store.save(KeyService.OPENROUTER, key)
    ds.edit {
      val ct = stringPreferencesKey("key_openrouter_ct")
      val raw = Base64.getDecoder().decode(it[ct])
      raw[0] = (raw[0].toInt() xor 1).toByte()
      it[ct] = Base64.getEncoder().encodeToString(raw)
    }
    assertNull(store.read(KeyService.OPENROUTER))
    assertFalse(store.hasKey(KeyService.OPENROUTER))
    scope.shutdown()
  }

  @Test
  fun invisibleCharactersAreDroppedOnSaveAndOnRead() = runBlocking {
    val (ds, scope) = open()
    val store = AndroidKeyStore(ds, cipher)
    store.save(KeyService.OPENROUTER, " sk-or\u200B-v1\uFEFF-abc\u00A0\n")
    assertEquals("sk-or-v1-abc", store.read(KeyService.OPENROUTER))
    // A key saved before the fix: ciphertext of the raw text.
    val sealed = cipher.encrypt("sk-\u200Bold".toByteArray(Charsets.UTF_8))
    ds.edit {
      it[stringPreferencesKey("key_deepgram_iv")] = Base64.getEncoder().encodeToString(sealed.iv)
      it[stringPreferencesKey("key_deepgram_ct")] =
        Base64.getEncoder().encodeToString(sealed.ciphertext)
    }
    assertEquals("sk-old", store.read(KeyService.DEEPGRAM))
    assertThrows(IllegalArgumentException::class.java) {
      runBlocking { store.save(KeyService.SONIOX, "\u200B\u200B") }
    }
    scope.shutdown()
  }
}

// cancel() alone does not wait: DataStore releases its file only once the Job completes.
private suspend fun CoroutineScope.shutdown() = coroutineContext[Job]!!.cancelAndJoin()
