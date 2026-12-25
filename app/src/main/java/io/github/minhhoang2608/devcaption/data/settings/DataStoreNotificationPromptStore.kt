package io.github.minhhoang2608.devcaption.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import io.github.minhhoang2608.devcaption.domain.NotificationPromptStore
import kotlinx.coroutines.flow.first

class DataStoreNotificationPromptStore(private val dataStore: DataStore<Preferences>) :
  NotificationPromptStore {
  override suspend fun refused(): Boolean = dataStore.data.first()[REFUSED] ?: false

  override suspend fun setRefused(value: Boolean) {
    dataStore.edit { it[REFUSED] = value }
  }

  override suspend fun neverRemind(): Boolean = dataStore.data.first()[NEVER_REMIND] ?: false

  override suspend fun setNeverRemind(value: Boolean) {
    dataStore.edit { it[NEVER_REMIND] = value }
  }

  private companion object {
    val REFUSED = booleanPreferencesKey("notification_permission_refused")
    val NEVER_REMIND = booleanPreferencesKey("notification_banner_never_remind")
  }
}
