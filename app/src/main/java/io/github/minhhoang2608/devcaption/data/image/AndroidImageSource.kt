package io.github.minhhoang2608.devcaption.data.image

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import io.github.minhhoang2608.devcaption.domain.image.ImageOpenError
import io.github.minhhoang2608.devcaption.domain.image.ImageRef
import io.github.minhhoang2608.devcaption.domain.image.ImageSource
import io.github.minhhoang2608.devcaption.domain.image.LoadedImage
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Decodes a content or file Uri to an upright bitmap whose long edge is at most 2,560 px. */
class AndroidImageSource(
  private val resolver: ContentResolver,
  private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ImageSource {
  override suspend fun open(ref: ImageRef): LoadedImage =
    withContext(dispatcher) {
      try {
        decode(Uri.parse(ref.uri))
      } catch (e: ImageOpenError) {
        throw e
      } catch (e: IOException) {
        throw fail(e)
      } catch (e: SecurityException) {
        throw fail(e)
      } catch (e: IllegalArgumentException) {
        throw fail(e)
      } catch (e: OutOfMemoryError) {
        throw fail(e)
      }
    }

  // The message never carries the Uri or the path.
  private fun fail(cause: Throwable) = ImageOpenError("Cannot open image", cause)

  private suspend fun decode(uri: Uri): LoadedImage {
    val orientation =
      input(uri).use {
        ExifInterface(it)
          .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
      }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    input(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw ImageOpenError("Cannot open image")
    currentCoroutineContext().ensureActive()
    val options =
      BitmapFactory.Options().apply {
        inSampleSize = ImageScaling.inSampleSize(bounds.outWidth, bounds.outHeight)
      }
    val decoded =
      input(uri).use { BitmapFactory.decodeStream(it, null, options) }
        ?: throw ImageOpenError("Cannot open image")
    currentCoroutineContext().ensureActive()
    return BitmapLoadedImage(orient(decoded, orientation))
  }

  private fun orient(src: Bitmap, orientation: Int): Bitmap {
    val t = ImageScaling.exifTransform(orientation)
    val (ow, oh) = ImageScaling.orientedSize(src.width, src.height, orientation)
    val (tw, th) = ImageScaling.targetSize(ow, oh)
    val scale = tw.toFloat() / ow
    val noop = t.rotationDegrees == 0 && !t.flipHorizontal && tw == ow && th == oh
    if (noop) return src
    val m = Matrix()
    if (t.flipHorizontal) m.postScale(-1f, 1f)
    if (t.rotationDegrees != 0) m.postRotate(t.rotationDegrees.toFloat())
    if (tw != ow || th != oh) m.postScale(scale, th.toFloat() / oh)
    val out = Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    if (out !== src) src.recycle()
    return out
  }

  private fun input(uri: Uri) =
    resolver.openInputStream(uri) ?: throw ImageOpenError("Cannot open image")
}
