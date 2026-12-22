package io.github.minhhoang2608.devcaption.domain.image

/** Longest edge, in pixels, of an image handed to text recognition. */
const val MAX_RECOGNITION_EDGE = 2560

/** A reference to an image to open (a content Uri as a string; the domain stays Android-free). */
@JvmInline value class ImageRef(val uri: String)

/** A decoded image. The real one wraps a Bitmap in `data/`. */
interface LoadedImage {
  /** Width in pixels. */
  val width: Int

  /** Height in pixels. */
  val height: Int
}

/** The image could not be opened or decoded. */
class ImageOpenError(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Opens an image. */
interface ImageSource {
  /**
   * Decodes [ref] to an EXIF-rotated image whose long edge is at most [MAX_RECOGNITION_EDGE].
   *
   * @throws ImageOpenError when it cannot be opened.
   */
  suspend fun open(ref: ImageRef): LoadedImage
}
