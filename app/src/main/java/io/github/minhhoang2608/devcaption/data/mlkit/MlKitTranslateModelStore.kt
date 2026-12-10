package io.github.minhhoang2608.devcaption.data.mlkit

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateRemoteModel

/** Real [TranslateModelStore]. The manager is obtained lazily, so constructing this is free. */
class MlKitTranslateModelStore : TranslateModelStore {
  private val manager: RemoteModelManager by lazy { RemoteModelManager.getInstance() }

  private fun model(lang: String) = TranslateRemoteModel.Builder(lang).build()

  override suspend fun isDownloaded(lang: String): Boolean =
    manager.isModelDownloaded(model(lang)).await()

  override suspend fun download(lang: String, requireWifi: Boolean) {
    val conditions = DownloadConditions.Builder().apply { if (requireWifi) requireWifi() }.build()
    manager.download(model(lang), conditions).await()
  }

  override suspend fun delete(lang: String) {
    manager.deleteDownloadedModel(model(lang)).await()
  }
}
