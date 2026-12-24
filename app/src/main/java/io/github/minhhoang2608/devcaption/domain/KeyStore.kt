package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

enum class KeyService {
  OPENROUTER,
  DEEPGRAM,
  SONIOX,
}

/** Secure storage of the API keys the user types in Cài đặt. */
interface KeyStore {
  suspend fun save(service: KeyService, key: String)

  suspend fun hasKey(service: KeyService): Boolean

  /** Key shown in the UI, see [maskKey]; null when no key is stored. */
  suspend fun masked(service: KeyService): String?

  suspend fun read(service: KeyService): String?

  suspend fun delete(service: KeyService)
}

/** Wraps a [KeyStore] and announces on [saves] the service of every key that was saved. */
class ObservableKeyStore(val delegate: KeyStore) : KeyStore by delegate {
  private val _saves = MutableSharedFlow<KeyService>(extraBufferCapacity = 8)
  val saves: SharedFlow<KeyService> = _saves

  override suspend fun save(service: KeyService, key: String) {
    delegate.save(service, key)
    _saves.emit(service)
  }
}

/**
 * Keeps only printable non-space ASCII (`!`..`~`). A pasted key often carries a zero-width space,
 * BOM, NBSP, tab or newline; real keys never do, and an HTTP header value with such a character is
 * rejected by OkHttp.
 */
fun cleanKey(raw: String): String = raw.filter { it in '!'..'~' }

/** First 3 characters, "…", last 4 characters. Keys shorter than 8 characters give "…" only. */
fun maskKey(key: String): String = if (key.length < 8) "…" else key.take(3) + "…" + key.takeLast(4)
