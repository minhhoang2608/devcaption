package io.github.minhhoang2608.devcaption.domain

/** Non-fatal notice attached to a [TranslateResult], for example why the fallback was used. */
enum class TranslateWarning(val code: String) {
  NoKey("openrouter_key_missing"),
  InvalidKey("openrouter_key_invalid"),
  NoModelAvailable("openrouter_no_model_available"),
}
