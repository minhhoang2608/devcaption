package io.github.minhhoang2608.devcaption.domain

/** An online engine that answers a ready-made [Prompt] with an explicit model. */
interface PromptCompletionEngine {
  suspend fun complete(prompt: Prompt, model: String): TranslateResult
}
