package io.github.minhhoang2608.devcaption.domain.image

/** A [LayoutAnalyzer] that fails the test when it is called. */
object ThrowingLayoutAnalyzer : LayoutAnalyzer {
  override suspend fun analyze(image: LoadedImage, lines: List<RecognizedLine>): LayoutResult =
    error("The layout analyzer must not be called")
}
