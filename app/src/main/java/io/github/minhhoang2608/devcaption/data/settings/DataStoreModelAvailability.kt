package io.github.minhhoang2608.devcaption.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringSetPreferencesKey
import io.github.minhhoang2608.devcaption.domain.ModelAvailability
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

class DataStoreModelAvailability(private val dataStore: DataStore<Preferences>) :
  ModelAvailability {
  override val unavailable: Flow<Set<String>> =
    dataStore.data
      .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
      .map { it[KEY] ?: emptySet() }

  override suspend fun markUnavailable(id: String) {
    dataStore.edit { it[KEY] = (it[KEY] ?: emptySet()) + id }
  }

  override suspend fun clear(id: String) {
    dataStore.edit { it[KEY] = (it[KEY] ?: emptySet()) - id }
  }

  private companion object {
    val KEY = stringSetPreferencesKey("unavailable_models")
  }
}
