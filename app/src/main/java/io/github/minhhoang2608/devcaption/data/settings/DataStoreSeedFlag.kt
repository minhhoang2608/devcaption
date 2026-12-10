package io.github.minhhoang2608.devcaption.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import io.github.minhhoang2608.devcaption.domain.SeedFlag
import kotlinx.coroutines.flow.first

class DataStoreSeedFlag(private val dataStore: DataStore<Preferences>) : SeedFlag {
  override suspend fun isSeeded(): Boolean = dataStore.data.first()[KEY] ?: false

  override suspend fun markSeeded() {
    dataStore.edit { it[KEY] = true }
  }

  private companion object {
    val KEY = booleanPreferencesKey("glossary_seeded")
  }
}
