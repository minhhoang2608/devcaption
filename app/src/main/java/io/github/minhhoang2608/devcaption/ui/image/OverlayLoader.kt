package io.github.minhhoang2608.devcaption.ui.image

import android.graphics.Bitmap
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.TypedValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.minhhoang2608.devcaption.data.image.BitmapLoadedImage
import io.github.minhhoang2608.devcaption.domain.image.ImageRef
import io.github.minhhoang2608.devcaption.domain.image.ImageSource
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslation
import io.github.minhhoang2608.devcaption.domain.image.overlay.OverlayPlan
import io.github.minhhoang2608.devcaption.domain.image.overlay.PixelSource
import io.github.minhhoang2608.devcaption.domain.image.overlay.TextMeasure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The picture and the plan the overlay view draws. Box coordinates are in image pixels. */
class OverlayContent(
  /** The picture; null draws a flat [fallbackArgb] rectangle (the E2E fake needs no bitmap). */
  val image: ImageBitmap?,
  val width: Int,
  val height: Int,
  val plan: OverlayPlan,
  val fallbackArgb: Int = 0xFF20262B.toInt(),
)

/** Builds [OverlayContent] for a translation without calling any engine. */
interface OverlayLoader {
  /** Returns null when the image cannot be opened again. */
  suspend fun load(ref: ImageRef, translation: ImageTranslation): OverlayContent?
}

/** Opens the image again through [ImageSource] and measures text with [StaticLayout]. */
class AndroidOverlayLoader(private val source: ImageSource, private val scaledDensity: Float) :
  OverlayLoader {
  override suspend fun load(ref: ImageRef, translation: ImageTranslation): OverlayContent? =
    try {
      val image = source.open(ref) as? BitmapLoadedImage ?: return null
      withContext(Dispatchers.Default) {
        val bitmap = image.bitmap
        OverlayContent(
          bitmap.asImageBitmap(),
          bitmap.width,
          bitmap.height,
          OverlayPlan.build(translation, BitmapPixelSource(bitmap), measure()),
        )
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      null
    }

  private fun measure() = TextMeasure { text, sizeSp, maxWidthPx ->
    val paint =
      TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
        textSize = sizeSp * scaledDensity
        typeface = Typeface.DEFAULT
      }
    StaticLayout.Builder.obtain(text, 0, text.length, paint, maxWidthPx.coerceAtLeast(1))
      .setAlignment(Layout.Alignment.ALIGN_NORMAL)
      .build()
      .height
  }

  companion object {
    fun scaledDensity(metrics: android.util.DisplayMetrics): Float =
      TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 1f, metrics)
  }
}

private class BitmapPixelSource(private val bitmap: Bitmap) : PixelSource {
  override val width: Int
    get() = bitmap.width

  override val height: Int
    get() = bitmap.height

  override fun pixel(x: Int, y: Int): Int =
    bitmap.getPixel(x.coerceIn(0, bitmap.width - 1), y.coerceIn(0, bitmap.height - 1))
}
