package io.github.minhhoang2608.devcaption.domain.image

/** Why the AI layout step gave no answer. The caller then falls back to the simple layout. */
enum class LayoutFailure {
  TIMEOUT,
  NETWORK,
  RATE_LIMITED,
  NO_MODEL,
  OTHER,
}

/** The answer of a [LayoutAnalyzer]: the raw reply text, or why there is none. */
sealed interface LayoutResult {
  data class Reply(val json: String) : LayoutResult

  data class Failed(val reason: LayoutFailure) : LayoutResult
}

/** Asks a vision model to group recognised [lines] of an [image] into blocks. */
interface LayoutAnalyzer {
  suspend fun analyze(image: LoadedImage, lines: List<RecognizedLine>): LayoutResult
}
