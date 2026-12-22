package io.github.minhhoang2608.devcaption.domain.image

import io.github.minhhoang2608.devcaption.domain.Direction
import kotlinx.coroutines.flow.Flow

/** Steps of translating an image. */
sealed interface ImageProgress {
  /** The image is being opened and its text read. */
  data object Reading : ImageProgress

  /** A vision model is grouping the lines into blocks. */
  data object Layouting : ImageProgress

  /** The text is being translated. */
  data object Translating : ImageProgress

  /** Finished. */
  data class Done(val result: ImageTranslation) : ImageProgress

  /** The image has no text. */
  data object NoText : ImageProgress

  /** The image could not be opened. */
  data object OpenFailed : ImageProgress

  /** Translation failed with [error]. */
  data class Failed(val error: Throwable?) : ImageProgress
}

/** Translates the text in an image. */
interface ImageTranslator {
  /** Emits progress for [ref]. A null [direction] means detect it from the text. */
  fun translate(ref: ImageRef, direction: Direction? = null): Flow<ImageProgress>
}
