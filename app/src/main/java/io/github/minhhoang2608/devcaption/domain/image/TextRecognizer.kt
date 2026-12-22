package io.github.minhhoang2608.devcaption.domain.image

/** Finds the text in an image. */
interface TextRecognizer {
  /** Lines in reading order, numbered from 1. An empty list means the image has no text. */
  suspend fun recognize(image: LoadedImage): List<RecognizedLine>
}
