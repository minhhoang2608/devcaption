package io.github.minhhoang2608.devcaption.domain

import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout

/**
 * OpenRouter models in user order (at most 2), then ML Kit. The rate limit, the daily cap,
 * offline-only mode, ML Kit picked on the Dịch screen ([TextEngine.MLKIT]) and a missing key skip
 * the online step without a call. Offline errors such as [TranslateError.OfflinePackMissing]
 * propagate unchanged. The engine does all usage counting for text translation: one LLM call per
 * real OpenRouter request, one offline call per ML Kit result.
 */
class FallbackTranslateEngine(
  private val online: ModelTranslateEngine,
  private val offline: TranslateEngine,
  private val settings: SettingsRepository,
  private val keyStore: KeyStore,
  private val rateLimiter: RateLimiter,
  private val usageCounter: UsageCounter,
  private val clock: Clock,
  private val availability: ModelAvailability,
  private val timeoutMillis: Long = 6_000,
) : TranslateEngine {

  override suspend fun translate(text: String, direction: Direction): TranslateResult {
    val s = settings.settings.first()
    if (s.offlineOnly || s.textEngine == TextEngine.MLKIT) return offlineCounted(text, direction)
    if (!keyStore.hasKey(KeyService.OPENROUTER)) {
      return offlineWith(text, direction, TranslateWarning.NoKey)
    }
    if (usageCounter.usage(clock.instant()).remaining <= 0) {
      return offlineCounted(text, direction)
    }
    val gone = availability.unavailable.first()
    val candidates = s.models.distinct().filterNot { it in gone }
    if (candidates.isEmpty()) {
      return offlineWith(text, direction, TranslateWarning.NoModelAvailable)
    }
    for (model in candidates.take(MAX_MODELS)) {
      val now = clock.instant()
      if (takesSlot(model, s.perMinuteLimit) && !rateLimiter.tryAcquire(now)) {
        // Limit on: stop (ML Kit). Limit off: only a free model is refused, a paid one may follow.
        if (s.perMinuteLimit) break else continue
      }
      usageCounter.record(now)
      try {
        val raw = withTimeout(timeoutMillis) { online.translate(text, direction, model) }
        val result = raw.copy(text = TranslationLabel.strip(text, raw.text))
        if (result.text.isBlank()) throw EmptyResponse()
        if (ReplyGuard.isChatReply(text, result.text, direction)) throw ChatReply()
        return result
      } catch (e: TimeoutCancellationException) {
        continue
      } catch (e: CancellationException) {
        throw e
      } catch (e: TranslateException) {
        when (e) {
          is ModelNotFound -> availability.markUnavailable(model)
          is NoCredit -> break
          is InvalidKey -> return offlineWith(text, direction, TranslateWarning.InvalidKey)
          else -> continue
        }
      } catch (e: Exception) {
        // Any unexpected engine error: this model failed, ML Kit is still reached. No message
        // is kept, it can quote the key.
        continue
      }
    }
    val allGone = availability.unavailable.first()
    if (s.models.all { it in allGone }) {
      return offlineWith(text, direction, TranslateWarning.NoModelAvailable)
    }
    return offlineCounted(text, direction)
  }

  private suspend fun offlineWith(
    text: String,
    direction: Direction,
    warning: TranslateWarning,
  ): TranslateResult = offlineCounted(text, direction).copy(warning = warning)

  /** Records the offline call only after ML Kit returned, so a missing pack counts nothing. */
  private suspend fun offlineCounted(text: String, direction: Direction): TranslateResult =
    offline.translate(text, direction).also { usageCounter.recordOffline(clock.instant()) }

  private companion object {
    const val MAX_MODELS = 2
  }
}
