package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.image.ImageOpenError
import io.github.minhhoang2608.devcaption.domain.image.ImageRef
import io.github.minhhoang2608.devcaption.domain.image.ImageSource
import io.github.minhhoang2608.devcaption.domain.image.LoadedImage

/** A decoded image that is only a size. */
data class FakeLoadedImage(override val width: Int, override val height: Int) : LoadedImage

/** Fake [ImageSource]: a 1080x720 image, or [ImageOpenError] in the UNOPENABLE scenario. */
class FakeImageSource(private val scenario: E2eImageScenario = E2eImageScenario.NORMAL) :
  ImageSource {
  private val _opened = mutableListOf<ImageRef>()

  /** The refs opened so far. */
  val opened: List<ImageRef>
    get() = _opened.toList()

  override suspend fun open(ref: ImageRef): LoadedImage {
    _opened += ref
    if (scenario == E2eImageScenario.UNOPENABLE) throw ImageOpenError("Cannot open ${ref.uri}")
    return FakeLoadedImage(1080, 720)
  }
}
