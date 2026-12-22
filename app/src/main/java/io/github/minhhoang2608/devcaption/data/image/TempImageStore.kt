package io.github.minhhoang2608.devcaption.data.image

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

/** A temp file for camera output and the Uri to hand to the camera app. */
data class TempImage(val file: File, val uri: Uri)

/** Creates and deletes temp images in cache/images, shared through the FileProvider. */
class TempImageStore(private val context: Context) {
  private val dir: File
    get() = File(context.cacheDir, "images")

  fun create(): TempImage {
    dir.mkdirs()
    val file = File(dir, "capture-${UUID.randomUUID()}.jpg")
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    return TempImage(file, uri)
  }

  /** True when the file was removed. Never throws. */
  fun delete(file: File): Boolean =
    try {
      file.delete()
    } catch (_: SecurityException) {
      false
    }

  /** Removes every temp image. */
  fun clear() {
    dir.listFiles()?.forEach { delete(it) }
  }
}
