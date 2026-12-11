package io.github.minhhoang2608.devcaption.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DataStoreSeedFlagTest {
  @TempDir lateinit var dir: File

  private fun <T> withStore(block: suspend (DataStoreSeedFlag, CoroutineScope) -> T): T =
    runBlocking {
      val scope = CoroutineScope(Dispatchers.IO + Job())
      try {
        val ds = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "f.preferences_pb") }
        block(DataStoreSeedFlag(ds), scope)
      } finally {
        scope.cancel()
      }
    }

  @Test
  fun defaultsToZeroAndKeepsTheMarkedVersion() = withStore { flag, _ ->
    assertEquals(0, flag.seededVersion())
    flag.markSeeded(2)
    assertEquals(2, flag.seededVersion())
  }

  @Test
  fun legacyBooleanFlagCountsAsVersionOne() = runBlocking {
    val scope = CoroutineScope(Dispatchers.IO + Job())
    val ds = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "l.preferences_pb") }
    ds.edit { it[booleanPreferencesKey("glossary_seeded")] = true }
    assertEquals(1, DataStoreSeedFlag(ds).seededVersion())
    scope.cancel()
  }
}
