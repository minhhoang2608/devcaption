package io.github.minhhoang2608.devcaption.data.image

import io.github.minhhoang2608.devcaption.domain.image.MAX_RECOGNITION_EDGE

/** Rotation (clockwise degrees) then optional horizontal flip that makes an EXIF image upright. */
data class ExifTransform(val rotationDegrees: Int, val flipHorizontal: Boolean)

/** Pure size and orientation maths for image decoding, kept free of Android types. */
object ImageScaling {
  /** The transform for an EXIF orientation value (1..8). Anything else is the identity. */
  fun exifTransform(orientation: Int): ExifTransform =
    when (orientation) {
      2 -> ExifTransform(0, true)
      3 -> ExifTransform(180, false)
      4 -> ExifTransform(180, true)
      5 -> ExifTransform(270, true)
      6 -> ExifTransform(90, false)
      7 -> ExifTransform(90, true)
      8 -> ExifTransform(270, false)
      else -> ExifTransform(0, false)
    }

  /** Size after applying the EXIF rotation: width and height swap for orientations 5..8. */
  fun orientedSize(width: Int, height: Int, orientation: Int): Pair<Int, Int> =
    if (orientation in 5..8) height to width else width to height

  /** Largest power-of-two sample size that keeps the long edge at or above [maxEdge]. */
  fun inSampleSize(width: Int, height: Int, maxEdge: Int = MAX_RECOGNITION_EDGE): Int {
    val long = maxOf(width, height)
    var sample = 1
    while (long / (sample * 2) >= maxEdge) sample *= 2
    return sample
  }

  /**
   * Final size: long edge at most [maxEdge], aspect ratio kept, never upscaled, edges at least 1.
   */
  fun targetSize(width: Int, height: Int, maxEdge: Int = MAX_RECOGNITION_EDGE): Pair<Int, Int> {
    val long = maxOf(width, height)
    if (long <= maxEdge) return width to height
    val scale = maxEdge.toDouble() / long
    return maxOf(1, Math.round(width * scale).toInt()) to
      maxOf(1, Math.round(height * scale).toInt())
  }
}
