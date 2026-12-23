package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.image.ImageRef
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslation
import io.github.minhhoang2608.devcaption.domain.image.overlay.OverlayPlan
import io.github.minhhoang2608.devcaption.domain.image.overlay.PixelSource
import io.github.minhhoang2608.devcaption.domain.image.overlay.TextMeasure
import io.github.minhhoang2608.devcaption.ui.image.ImagePicture
import io.github.minhhoang2608.devcaption.ui.image.OverlayContent
import io.github.minhhoang2608.devcaption.ui.image.OverlayLoader

/**
 * Fake [OverlayLoader]: no bitmap, a flat dark 1080x720 picture and a plan from a fixed text
 * measure.
 */
class FakeOverlayLoader : OverlayLoader {
  /** How many times [load] ran. */
  var calls = 0
    private set

  override suspend fun load(ref: ImageRef, translation: ImageTranslation): OverlayContent? {
    calls++
    val pixels =
      object : PixelSource {
        override val width = WIDTH
        override val height = HEIGHT

        override fun pixel(x: Int, y: Int) = BACKGROUND
      }
    // Every character is 8 px wide and a line is 20 px high at any size: stable across devices.
    val measure = TextMeasure { text, _, maxWidth ->
      val perLine = (maxWidth / 8).coerceAtLeast(1)
      ((text.length + perLine - 1) / perLine).coerceAtLeast(1) * 20
    }
    return OverlayContent(
      null,
      WIDTH,
      HEIGHT,
      OverlayPlan.build(translation, pixels, measure),
      BACKGROUND,
    )
  }

  override suspend fun picture(ref: ImageRef) = ImagePicture(null, WIDTH, HEIGHT)

  companion object {
    const val WIDTH = 1080
    const val HEIGHT = 720
    const val BACKGROUND: Int = 0xFF20262B.toInt()
  }
}
