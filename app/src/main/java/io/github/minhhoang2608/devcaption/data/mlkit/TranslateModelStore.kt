package io.github.minhhoang2608.devcaption.data.mlkit

/** Thin wrapper over ML Kit's `RemoteModelManager` so no ML Kit class is touched in unit tests. */
interface TranslateModelStore {
  suspend fun isDownloaded(lang: String): Boolean

  /** Suspends until the model is on the device. Throws on failure. */
  suspend fun download(lang: String, requireWifi: Boolean)

  suspend fun delete(lang: String)
}
