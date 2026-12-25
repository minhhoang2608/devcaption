package io.github.minhhoang2608.devcaption.domain

import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/**
 * Summarises a session transcript through OpenRouter. The whole transcript is masked once (code,
 * URLs, commands and identifiers survive byte for byte), split into parts that fit the token
 * budget, and the part summaries are merged by one last call. A part that fails gives
 * [SummaryFailure.PARTIAL], never a shortened summary.
 *
 * A paid model takes no slot while "Giới hạn 18 lượt/phút" is off (the daily cap still applies).
 * Live captions come first: a slot is taken only while more than [captionReserve] slots are left in
 * the rate limiter, otherwise the summary waits up to [maxWaitMs] for the window to refill.
 */
class OpenRouterSessionSummarizer(
  private val engine: PromptCompletionEngine,
  private val keyStore: KeyStore,
  private val settings: SettingsRepository,
  private val availability: ModelAvailability,
  private val glossary: GlossaryRepository,
  private val sessions: SessionRepository,
  private val labels: SpeakerLabels,
  private val me: String,
  private val rateLimiter: RateLimiter,
  private val usageCounter: UsageCounter,
  private val clock: Clock,
  private val tokenBudget: Int = TranscriptChunker.DEFAULT_TOKEN_BUDGET,
  private val captionReserve: Int = 6,
  private val maxWaitMs: Long = 60_000,
) : SessionSummarizer {

  private class Failed(val reason: SummaryFailure) : Exception()

  override suspend fun summarize(session: SessionDetail): SummarizeResult {
    if (!keyStore.hasKey(KeyService.OPENROUTER)) return fail(SummaryFailure.NO_KEY)
    val speakers = sessions.speakers(session.summary.id).first()
    val lines =
      session.segments
        .filter { it.textEn.isNotBlank() }
        .map { seg ->
          val name = labels.displayName(seg.speakerIndex, speakers[seg.speakerIndex], me)
          TranscriptChunker.line(name, seg.textEn)
        }
    if (lines.isEmpty()) return fail(SummaryFailure.API_ERROR)

    val speakerCount =
      session.segments.filter { it.textEn.isNotBlank() }.map { it.speakerIndex }.distinct().size
    val durationSec =
      session.summary.durationSec.takeIf { it > 0 }
        ?: ((session.segments.maxOfOrNull { it.startMs } ?: 0L) / 1000).toInt()
    val masked = ProtectedSegments.mask(lines.joinToString("\n"))
    val glossaryLines = GlossaryApplier.promptLines(masked.text, glossary.all())
    val parts = TranscriptChunker.split(masked.text.split('\n'), tokenBudget)

    return try {
      val summary =
        if (parts.size == 1) {
          call(
            SummaryPromptBuilder.part(
              parts[0],
              glossaryLines,
              speakerCount = speakerCount,
              targetPoints = SummaryPromptBuilder.targetPoints(durationSec),
            ),
            masked.segments,
            masked.text,
          )
        } else {
          val partSummaries =
            parts.mapIndexed { i, part ->
              try {
                call(
                  SummaryPromptBuilder.part(
                    part,
                    glossaryLines,
                    i,
                    parts.size,
                    speakerCount,
                    SummaryPromptBuilder.targetPoints(durationSec / parts.size),
                  ),
                  masked.segments,
                  masked.text,
                )
              } catch (e: Failed) {
                // A shortened summary would look complete, so say that a part is missing.
                throw if (e.reason == SummaryFailure.API_ERROR) Failed(SummaryFailure.PARTIAL)
                else e
              }
            }
          call(
            SummaryPromptBuilder.combine(
              partSummaries,
              glossaryLines,
              speakerCount,
              SummaryPromptBuilder.targetPoints(durationSec),
            ),
            masked.segments,
            masked.text,
          )
        }
      val restored = ProtectedSegments.restoreSummary(summary, masked.segments)
      var text = SummaryGroups.dropTitle((restored as RestoreResult.Ok).text)
      if (speakerCount <= 1) {
        text = SummaryGroups.dropGroups(text, listOf("quyết định", "việc cần làm"))
      }
      SummarizeResult.Success(SummaryEmptyGroups.drop(text))
    } catch (e: Failed) {
      fail(e.reason)
    }
  }

  private fun fail(reason: SummaryFailure) = SummarizeResult.Failure(reason)

  /** The still-masked reply of the first model that answers with usable text. */
  private suspend fun call(prompt: Prompt, segments: List<String>, source: String): String {
    var cjkFallback: String? = null
    val gone = availability.unavailable.first()
    val current = settings.settings.first()
    val perMinuteLimit = current.perMinuteLimit
    val models = current.models.distinct().filterNot { it in gone }
    if (models.isEmpty()) throw Failed(SummaryFailure.API_ERROR)
    for (model in models.take(MAX_MODELS)) {
      acquireSlot(model, perMinuteLimit)
      usageCounter.record(clock.instant())
      try {
        val text = engine.complete(prompt, model).text
        if (text.isBlank()) continue
        if (ProtectedSegments.restoreSummary(text, segments) is RestoreResult.Invalid) continue
        val clean = dropLeakedMarkers(text, segments)
        if (clean.isBlank()) continue
        if (CjkGuard.foreign(clean, source)) {
          if (cjkFallback == null) cjkFallback = clean
          continue
        }
        return clean
      } catch (e: CancellationException) {
        throw e
      } catch (e: TranslateException) {
        when (e) {
          is RateLimited,
          is NoCredit -> throw Failed(SummaryFailure.NO_CALLS_LEFT)
          is InvalidKey -> throw Failed(SummaryFailure.NO_KEY)
          is ServerError -> if (e.code == 0) throw Failed(SummaryFailure.NO_NETWORK)
          is ModelNotFound -> availability.markUnavailable(model)
          else -> Unit
        }
      } catch (e: Exception) {
        // Any other engine error: this model failed. No message is kept, it can quote the key.
      }
    }
    cjkFallback?.let {
      return CjkGuard.strip(it, source)
    }
    throw Failed(SummaryFailure.API_ERROR)
  }

  /** Drops reply lines that still hold a `⟦` or `⟧` once the placeholders are restored. */
  private fun dropLeakedMarkers(text: String, segments: List<String>): String =
    text
      .lines()
      .filter { line ->
        val restored = (ProtectedSegments.restoreSummary(line, segments) as? RestoreResult.Ok)?.text
        restored != null && !restored.contains('⟦') && !restored.contains('⟧')
      }
      .joinToString("\n")

  /** Takes one rate-limiter slot, but only while the live captions keep their reserve. */
  private suspend fun acquireSlot(model: String, perMinuteLimit: Boolean) {
    var waited = 0L
    while (true) {
      val now = clock.instant()
      if (usageCounter.usage(now).remaining <= 0) throw Failed(SummaryFailure.NO_CALLS_LEFT)
      if (!takesSlot(model, perMinuteLimit)) return
      if (rateLimiter.remaining(now) > captionReserve) {
        if (!rateLimiter.tryAcquire(now)) throw Failed(SummaryFailure.NO_CALLS_LEFT)
        return
      }
      if (waited >= maxWaitMs) throw Failed(SummaryFailure.NO_CALLS_LEFT)
      val step = minOf(WAIT_STEP_MS, maxWaitMs - waited)
      delay(step)
      waited += step
    }
  }

  private companion object {
    const val MAX_MODELS = 2
    const val WAIT_STEP_MS = 1_000L
  }
}
