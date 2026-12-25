package io.github.minhhoang2608.devcaption.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DataStoreNotificationPromptStoreTest {
  @TempDir lateinit var dir: File

  @Test
  fun defaultsToFalseAndValuesSurviveANewInstance() = runBlocking {
    val scope = CoroutineScope(Dispatchers.IO + Job())
    try {
      val ds = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "n.preferences_pb") }
      val first = DataStoreNotificationPromptStore(ds)
      assertFalse(first.refused())
      assertFalse(first.neverRemind())
      first.setRefused(true)
      first.setNeverRemind(true)
      val second = DataStoreNotificationPromptStore(ds)
      assertTrue(second.refused())
      assertTrue(second.neverRemind())
    } finally {
      scope.cancel()
    }
  }
}
