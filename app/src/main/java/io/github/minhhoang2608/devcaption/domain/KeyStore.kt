package io.github.minhhoang2608.devcaption.domain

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

/** First 3 characters, "…", last 4 characters. Keys shorter than 8 characters give "…" only. */
fun maskKey(key: String): String = if (key.length < 8) "…" else key.take(3) + "…" + key.takeLast(4)
