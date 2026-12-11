package io.github.minhhoang2608.devcaption.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import io.github.minhhoang2608.devcaption.domain.SeedFlag
import kotlinx.coroutines.flow.first

/**
 * Stores the seeded glossary version. Installs seeded before versions existed only have the old
 * `glossary_seeded` boolean, which counts as version 1.
 */
class DataStoreSeedFlag(private val dataStore: DataStore<Preferences>) : SeedFlag {
  override suspend fun seededVersion(): Int {
    val prefs = dataStore.data.first()
    return prefs[VERSION] ?: if (prefs[LEGACY_SEEDED] == true) 1 else 0
  }

  override suspend fun markSeeded(version: Int) {
    dataStore.edit {
      it[VERSION] = version
      it[LEGACY_SEEDED] = true
    }
  }

  private companion object {
    val LEGACY_SEEDED = booleanPreferencesKey("glossary_seeded")
    val VERSION = intPreferencesKey("glossary_seed_version")
  }
}
