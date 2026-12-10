package io.github.minhhoang2608.devcaption.domain

/** An online engine that translates with an explicit model, so the fallback chain can pick it. */
interface ModelTranslateEngine {
  suspend fun translate(text: String, direction: Direction, model: String): TranslateResult
}
