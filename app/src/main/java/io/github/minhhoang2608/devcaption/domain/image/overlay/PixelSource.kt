package io.github.minhhoang2608.devcaption.domain.image.overlay

/** Read access to image pixels, so the domain needs no Android Bitmap. */
interface PixelSource {
  val width: Int
  val height: Int

  /** ARGB pixel at ([x], [y]). */
  fun pixel(x: Int, y: Int): Int
}
