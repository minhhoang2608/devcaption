package io.github.minhhoang2608.devcaption.data.mlkit

import com.google.mlkit.nl.translate.TranslateLanguage
import io.github.minhhoang2608.devcaption.domain.OfflinePackManager
import io.github.minhhoang2608.devcaption.domain.PackState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Manages the EN and VI ML Kit translation models. Downloads are Wi-Fi only.
 *
 * ML Kit reports no byte progress, so the percent while downloading is estimated: it rises in steps
 * up to [MAX_ESTIMATE] while the download is pending and jumps to 100 on completion.
 */
class MlKitOfflinePackManager(
  private val store: TranslateModelStore,
  private val wifi: WifiStatus,
  private val tickMillis: Long = 1_000,
  private val languages: List<String> =
    listOf(TranslateLanguage.ENGLISH, TranslateLanguage.VIETNAMESE),
) : OfflinePackManager {
  private val mutableState = MutableStateFlow<PackState>(PackState.NotDownloaded)
  private val mutex = Mutex()
  private var initialized = false

  override val state: Flow<PackState> = mutableState.onStart { initialize() }

  private suspend fun initialize() {
    mutex.withLock {
      if (initialized) return
      initialized = true
      mutableState.value =
        try {
          if (languages.all { store.isDownloaded(it) }) PackState.Downloaded
          else PackState.NotDownloaded
        } catch (e: CancellationException) {
          initialized = false
          throw e
        } catch (_: Exception) {
          PackState.NotDownloaded
        }
    }
  }

  override suspend fun download() {
    if (!mutex.tryLock()) return // a download or delete is already running
    try {
      initialized = true
      if (!wifi.isOnWifi()) {
        mutableState.value = PackState.WifiRequired
        return
      }
      mutableState.value = PackState.Downloading(0)
      try {
        coroutineScope {
          val ticker = launch {
            var percent = 0
            while (percent < MAX_ESTIMATE) {
              delay(tickMillis)
              percent = minOf(percent + STEP, MAX_ESTIMATE)
              mutableState.value = PackState.Downloading(percent)
            }
          }
          for (lang in languages) {
            if (!store.isDownloaded(lang)) store.download(lang, requireWifi = true)
          }
          ticker.cancel()
        }
        mutableState.value = PackState.Downloading(100)
        mutableState.value = PackState.Downloaded
      } catch (e: CancellationException) {
        mutableState.value = PackState.NotDownloaded
        initialized = false // the next subscriber reads ML Kit again
        throw e
      } catch (_: Exception) {
        mutableState.value = if (wifi.isOnWifi()) PackState.Failed else PackState.WifiRequired
      }
    } finally {
      mutex.unlock()
    }
  }

  override suspend fun delete() {
    mutex.withLock {
      initialized = true
      for (lang in languages) {
        // ML Kit keeps English built in; a failed delete of one language must not block the rest.
        try {
          store.delete(lang)
        } catch (e: CancellationException) {
          throw e
        } catch (_: Exception) {}
      }
      mutableState.value = PackState.NotDownloaded
    }
  }

  private companion object {
    const val STEP = 5
    const val MAX_ESTIMATE = 90
  }
}
