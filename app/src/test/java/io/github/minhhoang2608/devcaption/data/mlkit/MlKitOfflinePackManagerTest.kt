package io.github.minhhoang2608.devcaption.data.mlkit

import app.cash.turbine.test
import io.github.minhhoang2608.devcaption.domain.PackState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeStore(val present: MutableSet<String> = mutableSetOf()) : TranslateModelStore {
  val downloads = mutableListOf<Pair<String, Boolean>>()
  val deletes = mutableListOf<String>()
  var gate: CompletableDeferred<Unit>? = null
  var failure: Exception? = null
  var onFail: () -> Unit = {}

  override suspend fun isDownloaded(lang: String) = lang in present

  override suspend fun download(lang: String, requireWifi: Boolean) {
    downloads += lang to requireWifi
    gate?.await()
    failure?.let {
      onFail()
      throw it
    }
    present += lang
  }

  override suspend fun delete(lang: String) {
    deletes += lang
    present -= lang
  }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MlKitOfflinePackManagerTest {
  private var onWifi = true
  private val store = FakeStore()

  private fun manager() =
    MlKitOfflinePackManager(store, { onWifi }, tickMillis = 100, languages = listOf("en", "vi"))

  @Test
  fun downloadAlwaysRequestsWifiCondition() = runTest {
    manager().download()
    assertEquals(listOf("en" to true, "vi" to true), store.downloads)
  }

  @Test
  fun cancelledDownload_readsStoreAgainOnNextSubscribe() = runTest {
    store.gate = CompletableDeferred()
    val m = manager()
    val job = launch { m.download() }
    runCurrent()
    job.cancel()
    runCurrent()
    store.present += listOf("en", "vi")
    assertEquals(PackState.Downloaded, m.state.first())
  }

  @Test
  fun noWifiEmitsWifiRequiredNotFailed() = runTest {
    onWifi = false
    val m = manager()
    m.download()
    assertTrue(store.downloads.isEmpty())
    m.state.test {
      assertEquals(PackState.WifiRequired, awaitItem())
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun wifiLostDuringDownloadEmitsWifiRequired() = runTest {
    store.failure = RuntimeException("net")
    store.onFail = { onWifi = false }
    val m = manager()
    m.download()
    m.state.test {
      assertEquals(PackState.WifiRequired, awaitItem())
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun otherErrorEmitsFailed() = runTest {
    store.failure = RuntimeException("boom")
    val m = manager()
    m.download()
    m.state.test {
      assertEquals(PackState.Failed, awaitItem())
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun downloadEmitsIncreasingPercentEndingInDownloaded() = runTest {
    store.gate = CompletableDeferred()
    val m = manager()
    val seen = mutableListOf<PackState>()
    val collector =
      backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
        m.state.collect { seen += it }
      }
    runCurrent()
    val job = launch { m.download() }
    advanceTimeBy(350)
    store.gate!!.complete(Unit)
    job.join()
    runCurrent()
    collector.cancel()
    val downloading = seen.filterIsInstance<PackState.Downloading>().map { it.percent }
    assertEquals(0, downloading.first())
    assertTrue(downloading.zipWithNext().all { (a, b) -> a < b })
    assertTrue(downloading.size >= 4)
    assertEquals(100, downloading.last())
    assertEquals(PackState.Downloading(100), seen[seen.size - 2])
    assertEquals(PackState.Downloaded, seen.last())
  }

  @Test
  fun concurrentDownloadIsIgnored() = runTest {
    store.gate = CompletableDeferred()
    val m = manager()
    val first = launch { m.download() }
    runCurrent()
    m.download()
    store.gate!!.complete(Unit)
    first.join()
    assertEquals(2, store.downloads.size)
  }

  @Test
  fun initialStateDownloadedWhenBothModelsPresent() = runTest {
    store.present += listOf("en", "vi")
    manager().state.test {
      assertEquals(PackState.Downloaded, awaitItem())
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun initialStateNotDownloadedWhenViMissing() = runTest {
    store.present += "en"
    manager().state.test {
      assertEquals(PackState.NotDownloaded, awaitItem())
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun deleteRemovesModelsAndEmitsNotDownloaded() = runTest {
    store.present += listOf("en", "vi")
    val m = manager()
    m.delete()
    assertTrue("vi" in store.deletes)
    m.state.test {
      assertEquals(PackState.NotDownloaded, awaitItem())
      cancelAndIgnoreRemainingEvents()
    }
  }
}
