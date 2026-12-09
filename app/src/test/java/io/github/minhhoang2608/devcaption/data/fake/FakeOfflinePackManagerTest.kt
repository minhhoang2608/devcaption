package io.github.minhhoang2608.devcaption.data.fake

import app.cash.turbine.test
import io.github.minhhoang2608.devcaption.domain.PackState
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FakeOfflinePackManagerTest {
  @Test
  fun downloadSteps() = runTest {
    val m = FakeOfflinePackManager()
    m.state.test {
      assertEquals(PackState.NotDownloaded, awaitItem())
      launch { m.download() }
      for (p in listOf(0, 25, 50, 75, 100)) assertEquals(PackState.Downloading(p), awaitItem())
      assertEquals(PackState.Downloaded, awaitItem())
    }
  }

  @Test
  fun deleteResets() = runTest {
    val m = FakeOfflinePackManager()
    m.download()
    m.delete()
    m.state.test { assertEquals(PackState.NotDownloaded, awaitItem()) }
  }

  @Test
  fun wifiRequired() = runTest {
    val m = FakeOfflinePackManager().apply { wifiAvailable = false }
    m.download()
    m.state.test { assertEquals(PackState.WifiRequired, awaitItem()) }
  }

  @Test
  fun failAt() = runTest {
    val m = FakeOfflinePackManager().apply { failAt = 50 }
    m.download()
    m.state.test { assertEquals(PackState.Failed, awaitItem()) }
  }
}
