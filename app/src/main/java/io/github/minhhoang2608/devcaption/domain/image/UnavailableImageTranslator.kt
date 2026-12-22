package io.github.minhhoang2608.devcaption.domain.image

import io.github.minhhoang2608.devcaption.domain.Direction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Placeholder for normal builds until the real image pipeline is wired. Always fails. */
object UnavailableImageTranslator : ImageTranslator {
  override fun translate(ref: ImageRef, direction: Direction?): Flow<ImageProgress> =
    flowOf(ImageProgress.Reading, ImageProgress.Failed(null))
}

/** Placeholder [ImageSource] for normal builds until the real one is wired. */
object UnavailableImageSource : ImageSource {
  override suspend fun open(ref: ImageRef): LoadedImage = throw ImageOpenError("Not available yet")
}

/** Placeholder [TextRecognizer] for normal builds until the real one is wired. */
object UnavailableTextRecognizer : TextRecognizer {
  override suspend fun recognize(image: LoadedImage): List<RecognizedLine> =
    throw IllegalStateException("Not available yet")
}
