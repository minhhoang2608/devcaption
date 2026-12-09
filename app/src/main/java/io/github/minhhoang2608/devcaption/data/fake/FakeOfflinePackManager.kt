package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.OfflinePackManager
import io.github.minhhoang2608.devcaption.domain.PackState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeOfflinePackManager(private val stepMs: Long = 200) : OfflinePackManager {
  private val _state = MutableStateFlow<PackState>(PackState.NotDownloaded)
  override val state: Flow<PackState> = _state

  var wifiAvailable = true

  /** When set, the download fails once it reaches this percent. */
  var failAt: Int? = null

  override suspend fun download() {
    if (!wifiAvailable) {
      _state.value = PackState.WifiRequired
      return
    }
    for (p in listOf(0, 25, 50, 75, 100)) {
      if (failAt == p) {
        _state.value = PackState.Failed
        return
      }
      _state.value = PackState.Downloading(p)
      delay(stepMs)
    }
    _state.value = PackState.Downloaded
  }

  override suspend fun delete() {
    _state.value = PackState.NotDownloaded
  }
}
