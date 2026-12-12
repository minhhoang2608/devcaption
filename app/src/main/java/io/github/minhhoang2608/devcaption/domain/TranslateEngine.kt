package io.github.minhhoang2608.devcaption.domain

/** Where a translation came from. [label] is shown next to the result. */
enum class TranslationSource(val label: String) {
  OPENROUTER("OpenRouter · free"),
  MLKIT("ML Kit · offline"),
}

data class TranslateResult(
  val text: String,
  val source: TranslationSource,
  val warning: TranslateWarning? = null,
  /** OpenRouter model that produced the text; null for ML Kit. */
  val model: String? = null,
  /** Id of the history item this result was saved as; null when it was not saved. */
  val historyId: Long? = null,
  /** Prompt size the model reported (OpenRouter `usage.prompt_tokens`); null when unknown. */
  val promptTokens: Int? = null,
  /** Thinking tokens the model reported (`usage.completion_tokens_details`); null when unknown. */
  val reasoningTokens: Int? = null,
)

/**
 * Translates text. Real engines (#6, #8) and the fallback chain implement this. Failures are thrown
 * as [TranslateError].
 */
interface TranslateEngine {
  suspend fun translate(text: String, direction: Direction): TranslateResult
}
