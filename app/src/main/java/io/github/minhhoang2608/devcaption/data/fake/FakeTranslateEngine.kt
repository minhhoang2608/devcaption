package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TranslateEngine
import io.github.minhhoang2608.devcaption.domain.TranslateResult
import io.github.minhhoang2608.devcaption.domain.TranslationSource

/** Deterministic engine for UI work, unit tests and E2E. No delay, no network. */
class FakeTranslateEngine(var source: TranslationSource = TranslationSource.OPENROUTER) :
  TranslateEngine {
  private val fixtures =
    mapOf(
      "The deployment failed on staging." to "Triển khai thất bại trên staging.",
      "Bản build bị lỗi." to "The build failed.",
    )

  override suspend fun translate(text: String, direction: Direction): TranslateResult {
    val out = fixtures[text] ?: if (direction == Direction.EN_VI) "[VI] $text" else "[EN] $text"
    return TranslateResult(out, source)
  }
}
