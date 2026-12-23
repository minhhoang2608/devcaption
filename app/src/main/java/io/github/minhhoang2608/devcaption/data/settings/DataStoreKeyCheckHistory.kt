package io.github.minhhoang2608.devcaption.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import io.github.minhhoang2608.devcaption.domain.KeyCheckHistory
import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.KeyService
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** One boolean per service in the settings file, `key_accepted_<service>`. */
class DataStoreKeyCheckHistory(private val dataStore: DataStore<Preferences>) : KeyCheckHistory {
  override val accepted: Flow<Map<KeyService, Boolean>> =
    dataStore.data
      .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
      .map { p ->
        KeyService.entries
          .mapNotNull { s -> p[entry(s)]?.let { accepted -> s to accepted } }
          .toMap()
      }
      .distinctUntilChanged()

  override suspend fun record(service: KeyService, result: KeyCheckResult) {
    val accepted =
      when (result) {
        KeyCheckResult.Valid -> true
        KeyCheckResult.Invalid -> false
        KeyCheckResult.NoNetwork,
        is KeyCheckResult.Other -> return
      }
    dataStore.edit { it[entry(service)] = accepted }
  }

  override suspend fun clear(service: KeyService) {
    dataStore.edit { it.remove(entry(service)) }
  }

  private fun entry(service: KeyService) =
    booleanPreferencesKey("key_accepted_${service.name.lowercase()}")
}
