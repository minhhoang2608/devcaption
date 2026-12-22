package io.github.minhhoang2608.devcaption.data.openrouter

import android.graphics.Bitmap
import io.github.minhhoang2608.devcaption.data.image.BitmapLoadedImage
import io.github.minhhoang2608.devcaption.data.image.ImageScaling
import io.github.minhhoang2608.devcaption.domain.image.LoadedImage
import java.io.ByteArrayOutputStream

/** Longest edge, in pixels, of the picture sent to a vision model. */
const val MAX_VISION_EDGE = 1280

/** Turns a decoded image into the JPEG bytes sent to a vision model. */
fun interface VisionImageEncoder {
  fun encode(image: LoadedImage): ByteArray
}

/**
 * Scales to [MAX_VISION_EDGE] and re-encodes as JPEG. [Bitmap.compress] writes a plain JFIF file,
 * so no EXIF or GPS data from the original survives.
 */
object JpegVisionImageEncoder : VisionImageEncoder {
  private const val QUALITY = 85

  override fun encode(image: LoadedImage): ByteArray {
    val bitmap = (image as BitmapLoadedImage).bitmap
    val (w, h) = ImageScaling.targetSize(bitmap.width, bitmap.height, MAX_VISION_EDGE)
    val scaled =
      if (w == bitmap.width && h == bitmap.height) bitmap
      else Bitmap.createScaledBitmap(bitmap, w, h, true)
    try {
      val out = ByteArrayOutputStream()
      scaled.compress(Bitmap.CompressFormat.JPEG, QUALITY, out)
      return out.toByteArray()
    } finally {
      if (scaled !== bitmap) scaled.recycle()
    }
  }
}
