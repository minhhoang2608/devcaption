package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.domain.TranslateEngine
import io.github.minhhoang2608.devcaption.domain.TranslateError
import io.github.minhhoang2608.devcaption.domain.TranslateResult
import io.github.minhhoang2608.devcaption.domain.TranslateWarning
import io.github.minhhoang2608.devcaption.domain.TranslationSource

/**
 * Deterministic engine for UI work, unit tests and E2E. No delay, no network.
 *
 * [failWith] makes every call throw. With [e2eHooks] (E2E build only) two magic inputs trigger
 * fallback behaviour for Maestro: [OFFLINE_INPUT] and [PACK_MISSING_INPUT]. When [textEngine] says
 * ML Kit was picked on the Dịch screen, results are labelled ML Kit, like the real chain.
 */
class FakeTranslateEngine(
  var source: TranslationSource = TranslationSource.OPENROUTER,
  private val e2eHooks: Boolean = false,
  private val textEngine: (suspend () -> TextEngine)? = null,
) : TranslateEngine {
  private val fixtures =
    mapOf(
      "The deployment failed on staging." to "Triển khai thất bại trên staging.",
      "We need to rollback the deploy before the merge." to "Cần rollback deploy trước khi merge.",
      "Can we move the release to Thursday?" to
        "Chúng ta có thể dời ngày release sang thứ Năm không?",
      "Bản build bị lỗi." to "The build failed.",
    )

  private var failure: TranslateError? = null

  /** Warning attached to every successful result. */
  var warning: TranslateWarning? = null

  /** Makes [translate] throw [error]; `null` clears it. */
  fun failWith(error: TranslateError?) {
    failure = error
  }

  override suspend fun translate(text: String, direction: Direction): TranslateResult {
    failure?.let { throw it }
    if (e2eHooks) {
      when (text.trim()) {
        OFFLINE_INPUT ->
          return TranslateResult("[VI] $OFFLINE_INPUT", TranslationSource.MLKIT, warning)
        PACK_MISSING_INPUT -> throw TranslateError.OfflinePackMissing
      }
    }
    val out = fixtures[text] ?: if (direction == Direction.EN_VI) "[VI] $text" else "[EN] $text"
    val picked = if (textEngine?.invoke() == TextEngine.MLKIT) TranslationSource.MLKIT else source
    return TranslateResult(out, picked, warning)
  }

  companion object {
    const val OFFLINE_INPUT = "offline-test"
    const val PACK_MISSING_INPUT = "pack-missing-test"
  }
}
