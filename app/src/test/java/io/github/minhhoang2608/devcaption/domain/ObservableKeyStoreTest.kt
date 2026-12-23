package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ObservableKeyStoreTest {
  @Test
  fun save_emitsTheService_deleteDoesNot() =
    runTest(UnconfinedTestDispatcher()) {
      val store = ObservableKeyStore(InMemoryKeyStore())
      val seen = mutableListOf<KeyService>()
      val job = launch { store.saves.toList(seen) }
      store.save(KeyService.DEEPGRAM, "sk-1234567890")
      store.delete(KeyService.DEEPGRAM)
      assertEquals(listOf(KeyService.DEEPGRAM), seen)
      assertEquals(null, store.read(KeyService.DEEPGRAM))
      job.cancel()
    }
}
