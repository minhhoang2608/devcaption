package io.github.minhhoang2608.devcaption.data.mlkit

import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateRemoteModel
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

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

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
  addOnSuccessListener { cont.resume(it) }
  addOnFailureListener { cont.resumeWithException(it) }
  addOnCanceledListener { cont.cancel() }
}
