package io.github.minhhoang2608.devcaption.ui.history

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

object TranscriptShare {
  fun writeCacheFile(context: Context, name: String, content: String): File {
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    return File(dir, name).apply { writeText(content) }
  }

  fun buildShareIntent(uri: Uri, mime: String): Intent =
    Intent(Intent.ACTION_SEND).apply {
      type = mime
      putExtra(Intent.EXTRA_STREAM, uri)
      clipData = ClipData.newRawUri(null, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

  fun authority(context: Context) = "${context.packageName}.fileprovider"

  fun share(context: Context, request: ExportRequest) {
    val file = writeCacheFile(context, request.fileName, request.content)
    val uri = FileProvider.getUriForFile(context, authority(context), file)
    val chooser = Intent.createChooser(buildShareIntent(uri, request.format.mime), null)
    if (context !is android.app.Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(chooser)
  }
}
