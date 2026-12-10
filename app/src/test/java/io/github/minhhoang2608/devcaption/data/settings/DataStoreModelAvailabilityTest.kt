package io.github.minhhoang2608.devcaption.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DataStoreModelAvailabilityTest {
  @TempDir lateinit var dir: File

  private fun open(): Pair<DataStoreModelAvailability, CoroutineScope> {
    val scope = CoroutineScope(Dispatchers.IO + Job())
    val ds = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "a.preferences_pb") }
    return DataStoreModelAvailability(ds) to scope
  }

  private suspend fun CoroutineScope.shutdown() = (coroutineContext[Job])!!.cancelAndJoin()

  @Test
  fun emptyFileIsEmptySet() = runBlocking {
    val (a, scope) = open()
    assertEquals(emptySet<String>(), a.unavailable.first())
    scope.shutdown()
  }

  @Test
  fun persistsAcrossRecreationAndIsIdempotent() = runBlocking {
    val (a, scope) = open()
    a.markUnavailable("A")
    a.markUnavailable("A")
    a.markUnavailable("B")
    a.clear("B")
    scope.shutdown()
    val (b, scope2) = open()
    assertEquals(setOf("A"), b.unavailable.first())
    scope2.shutdown()
  }
}
