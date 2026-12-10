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

class DataStoreSeedFlagTest {
  @TempDir lateinit var dir: File

  @Test
  fun defaultsToFalseAndIsTrueAfterMarkSeeded() = runBlocking {
    val scope = CoroutineScope(Dispatchers.IO + Job())
    val ds = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "f.preferences_pb") }
    val flag = DataStoreSeedFlag(ds)
    assertFalse(flag.isSeeded())
    flag.markSeeded()
    assertTrue(flag.isSeeded())
    scope.cancel()
  }
}
