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

  /**
   * Deletes the cache file behind one of our `content://<pkg>.fileprovider/images/<name>` Uris.
   * Foreign Uris and names that would leave cache/images are ignored.
   */
  fun deleteByUri(uri: String): Boolean {
    val parsed = Uri.parse(uri)
    if (parsed.scheme != "content" || parsed.authority != "${context.packageName}.fileprovider")
      return false
    val segments = parsed.pathSegments
    if (segments.size != 2 || segments[0] != "images") return false
    val name = segments[1]
    if (name.isEmpty() || name == ".." || name == "." || name.contains('/')) return false
    return delete(File(dir, name))
  }

  /** Removes every temp image. */
  fun clear() {
    dir.listFiles()?.forEach { delete(it) }
  }
}
