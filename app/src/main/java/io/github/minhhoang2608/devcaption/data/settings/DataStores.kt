package io.github.minhhoang2608.devcaption.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

/** Settings and encrypted keys live in separate files. */
val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

val Context.secureKeysDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "secure_keys")
