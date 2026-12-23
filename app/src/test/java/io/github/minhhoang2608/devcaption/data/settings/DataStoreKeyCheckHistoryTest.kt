package io.github.minhhoang2608.devcaption.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import io.github.minhhoang2608.devcaption.data.fake.FakeKeyCheckHistory
import io.github.minhhoang2608.devcaption.domain.KeyCheckHistory
import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.KeyService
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

class DataStoreKeyCheckHistoryTest {
  @TempDir lateinit var dir: File

  private val or = KeyService.OPENROUTER
  private val dg = KeyService.DEEPGRAM

  private fun open(): Pair<KeyCheckHistory, CoroutineScope> {
    val scope = CoroutineScope(Dispatchers.IO + Job())
    val ds = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "h.preferences_pb") }
    return DataStoreKeyCheckHistory(ds) to scope
  }

  private suspend fun CoroutineScope.shutdown() = (coroutineContext[Job])!!.cancelAndJoin()

  /** The contract shared by the real class and the Fake. */
  private suspend fun checkContract(h: KeyCheckHistory) {
    assertEquals(emptyMap<KeyService, Boolean>(), h.accepted.first())
    h.record(or, KeyCheckResult.NoNetwork)
    h.record(or, KeyCheckResult.Other("server error", 500))
    assertEquals(emptyMap<KeyService, Boolean>(), h.accepted.first())
    h.record(or, KeyCheckResult.Valid)
    h.record(dg, KeyCheckResult.Invalid)
    assertEquals(mapOf(or to true, dg to false), h.accepted.first())
    h.record(or, KeyCheckResult.NoNetwork)
    h.record(dg, KeyCheckResult.Other("server error"))
    assertEquals(mapOf(or to true, dg to false), h.accepted.first())
    h.record(or, KeyCheckResult.Invalid)
    h.clear(dg)
    assertEquals(mapOf(or to false), h.accepted.first())
  }

  @Test
  fun realFollowsTheContract() = runBlocking {
    val (h, scope) = open()
    checkContract(h)
    scope.shutdown()
  }

  @Test fun fakeFollowsTheContract() = runBlocking { checkContract(FakeKeyCheckHistory()) }

  @Test
  fun answersSurviveARestart() = runBlocking {
    val (h, scope) = open()
    h.record(or, KeyCheckResult.Valid)
    h.record(dg, KeyCheckResult.Invalid)
    scope.shutdown()
    val (again, scope2) = open()
    assertEquals(mapOf(or to true, dg to false), again.accepted.first())
    scope2.shutdown()
  }
}
