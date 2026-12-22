package io.github.minhhoang2608.devcaption.data.image

import io.github.minhhoang2608.devcaption.domain.image.LoadedImage
import io.github.minhhoang2608.devcaption.domain.image.RecognizedLine
import io.github.minhhoang2608.devcaption.domain.image.TextRecognizer

/** Builds the real recognizer on first use, so nothing loads ML Kit before an image is read. */
class LazyTextRecognizer(create: () -> TextRecognizer) : TextRecognizer {
  private val built = lazy(create)

  override suspend fun recognize(image: LoadedImage): List<RecognizedLine> =
    built.value.recognize(image)
}
