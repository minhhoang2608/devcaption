package io.github.minhhoang2608.devcaption.data.secure

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStore
import io.github.minhhoang2608.devcaption.domain.cleanKey
import io.github.minhhoang2608.devcaption.domain.maskKey
import java.security.GeneralSecurityException
import java.util.Base64
import kotlinx.coroutines.flow.first

/** [KeyStore] that keeps AES-GCM ciphertext + IV (Base64) in DataStore, one entry per service. */
class AndroidKeyStore(
  private val dataStore: DataStore<Preferences>,
  private val cipher: KeyCipher,
) : KeyStore {
  private fun ivKey(s: KeyService) = stringPreferencesKey("key_${s.name.lowercase()}_iv")

  private fun ctKey(s: KeyService) = stringPreferencesKey("key_${s.name.lowercase()}_ct")

  override suspend fun save(service: KeyService, key: String) {
    val trimmed = cleanKey(key)
    require(trimmed.isNotEmpty()) { "API key must not be blank" }
    val sealed = cipher.encrypt(trimmed.toByteArray(Charsets.UTF_8))
    dataStore.edit {
      it[ivKey(service)] = Base64.getEncoder().encodeToString(sealed.iv)
      it[ctKey(service)] = Base64.getEncoder().encodeToString(sealed.ciphertext)
    }
  }

  override suspend fun hasKey(service: KeyService): Boolean =
    dataStore.data.first().contains(ctKey(service))

  override suspend fun masked(service: KeyService): String? = read(service)?.let(::maskKey)

  override suspend fun read(service: KeyService): String? {
    val prefs = dataStore.data.first()
    val iv = prefs[ivKey(service)] ?: return null
    val ct = prefs[ctKey(service)] ?: return null
    return try {
      val plain =
        cipher.decrypt(Sealed(Base64.getDecoder().decode(iv), Base64.getDecoder().decode(ct)))
      cleanKey(String(plain, Charsets.UTF_8)).ifEmpty { null }
    } catch (_: GeneralSecurityException) {
      // Broken entry (e.g. Keystore key invalidated): drop it so the user re-enters the key.
      delete(service)
      null
    } catch (_: IllegalArgumentException) {
      delete(service)
      null
    }
  }

  override suspend fun delete(service: KeyService) {
    dataStore.edit {
      it.remove(ivKey(service))
      it.remove(ctKey(service))
    }
  }

  override fun toString(): String = "AndroidKeyStore"
}
