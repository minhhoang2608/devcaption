package io.github.minhhoang2608.devcaption.domain

import java.time.Clock
import kotlin.coroutines.cancellation.CancellationException

/**
 * Saves every successful text translation to [history]. Failures of [delegate] propagate and store
 * nothing; a failing history write never changes the result. The text is never logged.
 */
class HistoryRecordingTranslateEngine(
  internal val delegate: TranslateEngine,
  private val history: HistoryRepository,
  private val clock: Clock,
) : TranslateEngine {
  override suspend fun translate(text: String, direction: Direction): TranslateResult {
    val result = delegate.translate(text, direction)
    try {
      history.add(
        HistoryItem(
          source = text,
          result = result.text,
          direction = direction,
          engine = result.source.label,
          favorite = false,
          createdAt = clock.millis(),
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      // Storage problems must not break the translation.
    }
    return result
  }
}
