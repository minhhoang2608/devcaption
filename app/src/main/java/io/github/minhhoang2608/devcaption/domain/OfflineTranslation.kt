package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** How long the pack may take to report its state before it counts as not downloaded. */
private const val PACK_STATE_TIMEOUT_MS = 1_000L

/**
 * True when text translation needs no OpenRouter key: "Chỉ dùng offline" is on, or ML Kit is chosen
 * and its pack is downloaded.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun translatesOffline(settings: SettingsRepository, pack: OfflinePackManager): Flow<Boolean> =
  settings.settings
    .map { it.offlineOnly to it.textEngine }
    .distinctUntilChanged()
    .flatMapLatest { (offlineOnly, engine) ->
      when {
        offlineOnly -> flowOf(true)
        engine == TextEngine.MLKIT -> pack.downloaded()
        else -> flowOf(false)
      }
    }
    .distinctUntilChanged()

/** The real manager reports nothing to a new collector while a download is running. */
private fun OfflinePackManager.downloaded(): Flow<Boolean> = channelFlow {
  val timeout = launch {
    delay(PACK_STATE_TIMEOUT_MS)
    send(false)
  }
  state.collect {
    timeout.cancel()
    send(it == PackState.Downloaded)
  }
}
