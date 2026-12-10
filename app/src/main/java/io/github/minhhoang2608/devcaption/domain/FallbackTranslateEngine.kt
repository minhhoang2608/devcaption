package io.github.minhhoang2608.devcaption.domain

import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout

/**
 * OpenRouter models in user order (at most 2), then ML Kit. The rate limit, the daily cap,
 * offline-only mode and a missing key skip the online step without a call. Offline errors such as
 * [TranslateError.OfflinePackMissing] propagate unchanged.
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
    if (s.offlineOnly) return offline.translate(text, direction)
    if (!keyStore.hasKey(KeyService.OPENROUTER)) {
      return offlineWith(text, direction, TranslateWarning.NoKey)
    }
    if (usageCounter.usage(clock.instant()).remaining <= 0) {
      return offline.translate(text, direction)
    }
    val gone = availability.unavailable.first()
    val candidates = s.models.distinct().filterNot { it in gone }
    if (candidates.isEmpty()) {
      return offlineWith(text, direction, TranslateWarning.NoModelAvailable)
    }
    for (model in candidates.take(MAX_MODELS)) {
      val now = clock.instant()
      if (!rateLimiter.tryAcquire(now)) break
      usageCounter.record(now)
      try {
        return withTimeout(timeoutMillis) { online.translate(text, direction, model) }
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
      }
    }
    val allGone = availability.unavailable.first()
    if (s.models.all { it in allGone }) {
      return offlineWith(text, direction, TranslateWarning.NoModelAvailable)
    }
    return offline.translate(text, direction)
  }

  private suspend fun offlineWith(
    text: String,
    direction: Direction,
    warning: TranslateWarning,
  ): TranslateResult = offline.translate(text, direction).copy(warning = warning)

  private companion object {
    const val MAX_MODELS = 2
  }
}
