package io.github.minhhoang2608.devcaption.domain.image

/** Why the AI layout step gave no answer. The caller then falls back to the simple layout. */
enum class LayoutFailure {
  TIMEOUT,
  NETWORK,
  RATE_LIMITED,
  MODEL_NOT_FOUND,
  NO_MODEL,
  EMPTY_REPLY,
  INVALID_REPLY,
  OTHER,
}

/** One failed call of the AI layout step. Holds ids and codes only, never text, keys or images. */
data class LayoutAttempt(
  val model: String?,
  val reason: LayoutFailure,
  val httpStatus: Int? = null,
) {
  fun line(): String =
    "layout_failed model=${model ?: "-"} reason=${reason.name} http=${httpStatus ?: "-"}"
}

/** Receives every failed attempt of the AI layout step. */
fun interface LayoutLog {
  fun layoutFailed(attempt: LayoutAttempt)
}

object NoLayoutLog : LayoutLog {
  override fun layoutFailed(attempt: LayoutAttempt) = Unit
}

/** The answer of a [LayoutAnalyzer]: the raw reply text, or why there is none. */
sealed interface LayoutResult {
  data class Reply(val json: String, val attempts: List<LayoutAttempt> = emptyList()) :
    LayoutResult

  data class Failed(val reason: LayoutFailure, val attempts: List<LayoutAttempt> = emptyList()) :
    LayoutResult
}

/** Asks a vision model to group recognised [lines] of an [image] into blocks. */
interface LayoutAnalyzer {
  suspend fun analyze(image: LoadedImage, lines: List<RecognizedLine>): LayoutResult
}
