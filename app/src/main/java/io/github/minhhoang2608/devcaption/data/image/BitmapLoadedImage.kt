package io.github.minhhoang2608.devcaption.data.image

import android.graphics.Bitmap
import io.github.minhhoang2608.devcaption.domain.image.LoadedImage

/** A [LoadedImage] backed by an Android [Bitmap]. */
class BitmapLoadedImage(val bitmap: Bitmap) : LoadedImage {
  override val width: Int
    get() = bitmap.width

  override val height: Int
    get() = bitmap.height
}
