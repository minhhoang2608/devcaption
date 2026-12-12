package io.github.minhhoang2608.devcaption.domain

/** An online engine that answers a ready-made [Prompt] with an explicit model. */
interface PromptCompletionEngine {
  suspend fun complete(prompt: Prompt, model: String): TranslateResult

  /**
   * Like [complete], but reports the reply received so far (the whole text each time) through
   * [onText] while it arrives. An engine that cannot stream answers once, with no partial text.
   */
  suspend fun stream(
    prompt: Prompt,
    model: String,
    onText: suspend (String) -> Unit,
  ): TranslateResult = complete(prompt, model)
}
