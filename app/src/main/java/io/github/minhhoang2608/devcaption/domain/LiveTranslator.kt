package io.github.minhhoang2608.devcaption.domain

import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout

enum class LiveSource {
  Online,
  Offline,
}

/** Why a live translation came from the offline engine. */
enum class LiveWarning {
  OfflinePackMissing,
  NoKey,
  InvalidKey,

  /** The [CaptionQueue] was over the per-minute limit and sent the batch offline. */
  PerMinuteLimit,
  DailyCap,
  OfflineOnly,

  /** The model took longer than the timeout. */
  Timeout,

  /** The model or server failed, or no model is available. */
  ModelError,
}

/** One English sentence and its Vietnamese translation; null when no engine could translate it. */
data class LiveSentence(val en: String, val vietnamese: String?)

data class LiveTranslation(
  val sentences: List<LiveSentence>,
  val source: LiveSource,
  val model: String? = null,
  val warning: LiveWarning? = null,
  /** Prompt size of the online request, as the model reported it. */
  val promptTokens: Int? = null,
  /** Thinking tokens of the online request; above zero means the model still thought. */
  val reasoningTokens: Int? = null,
)

/** Translates one caption batch. Never throws (except cancellation). */
interface LiveTranslator {
  suspend fun translate(batch: CaptionBatch, context: LiveContext): LiveTranslation
}

/**
 * One LLM call per batch (the [CaptionQueue] already took the rate-limit slot, so the limiter is
 * not asked again), with ML Kit offline as the fallback for every failure.
 */
class RealLiveTranslator(
  private val online: PromptCompletionEngine,
  private val offline: TranslateEngine,
  private val settings: SettingsRepository,
  private val keyStore: KeyStore,
  private val glossary: GlossaryRepository,
  private val usageCounter: UsageCounter,
  private val availability: ModelAvailability,
  private val clock: Clock,
  private val timeoutMillis: Long = 6_000,
) : LiveTranslator {

  override suspend fun translate(batch: CaptionBatch, context: LiveContext): LiveTranslation {
    val s = settings.settings.first()
    val warning =
      when {
        s.offlineOnly -> LiveWarning.OfflineOnly
        batch.engine == CaptionEngine.Offline -> LiveWarning.PerMinuteLimit
        !keyStore.hasKey(KeyService.OPENROUTER) -> LiveWarning.NoKey
        usageCounter.usage(clock.instant()).remaining <= 0 -> LiveWarning.DailyCap
        else -> {
          val gone = availability.unavailable.first()
          val model = s.models.firstOrNull { it !in gone }
          if (model == null) {
            LiveWarning.ModelError
          } else {
            when (val r = tryOnline(batch, context, s.keepTerms, model)) {
              is Attempt.Done -> return r.translation
              is Attempt.Failed -> r.warning
            }
          }
        }
      }
    return offlineTranslate(batch, context, warning)
  }

  private sealed interface Attempt {
    data class Done(val translation: LiveTranslation) : Attempt

    data class Failed(val warning: LiveWarning = LiveWarning.ModelError) : Attempt
  }

  private suspend fun tryOnline(
    batch: CaptionBatch,
    context: LiveContext,
    keepTerms: Boolean,
    model: String,
  ): Attempt {
    val masked = ProtectedSegments.mask(batch.sentences.joinToString("\n"))
    val prompt =
      PromptBuilder.live(
        Direction.EN_VI,
        keepTerms,
        GlossaryApplier.promptLines(masked.text, glossary.all()),
        context.recent(),
        masked.text,
      )
    val now = clock.instant()
    usageCounter.record(now)
    val result =
      try {
        withTimeout(timeoutMillis) { online.complete(prompt, model) }
      } catch (e: TimeoutCancellationException) {
        return Attempt.Failed(LiveWarning.Timeout)
      } catch (e: CancellationException) {
        throw e
      } catch (e: TranslateException) {
        return when (e) {
          is ModelNotFound -> {
            availability.markUnavailable(model)
            Attempt.Failed()
          }
          is InvalidKey -> Attempt.Failed(LiveWarning.InvalidKey)
          is Timeout -> Attempt.Failed(LiveWarning.Timeout)
          else -> Attempt.Failed()
        }
      } catch (e: Exception) {
        return Attempt.Failed()
      }
    val restored =
      when (val r = ProtectedSegments.restore(result.text, masked.segments)) {
        is RestoreResult.Ok -> r.text
        is RestoreResult.Invalid -> return Attempt.Failed()
      }
    val lines = restored.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
    val sentences =
      if (lines.size == batch.sentences.size) {
        batch.sentences.zip(lines) { en, vi -> LiveSentence(en, vi) }
      } else {
        batch.sentences.mapIndexed { i, en ->
          LiveSentence(en, if (i == 0) restored.trim().ifEmpty { null } else null)
        }
      }
    remember(context, sentences)
    return Attempt.Done(
      LiveTranslation(
        sentences,
        LiveSource.Online,
        result.model ?: model,
        promptTokens = result.promptTokens,
        reasoningTokens = result.reasoningTokens,
      )
    )
  }

  private suspend fun offlineTranslate(
    batch: CaptionBatch,
    context: LiveContext,
    warning: LiveWarning,
  ): LiveTranslation {
    val engine = ProtectedTranslateEngine(offline)
    var packMissing = false
    val sentences =
      batch.sentences.map { en ->
        if (packMissing) {
          LiveSentence(en, null)
        } else {
          try {
            LiveSentence(en, engine.translate(en, Direction.EN_VI).text)
          } catch (e: CancellationException) {
            throw e
          } catch (e: TranslateError.OfflinePackMissing) {
            packMissing = true
            LiveSentence(en, null)
          } catch (e: Exception) {
            LiveSentence(en, null)
          }
        }
      }
    usageCounter.recordOffline(clock.instant())
    remember(context, sentences)
    return LiveTranslation(
      sentences,
      LiveSource.Offline,
      warning = if (packMissing) LiveWarning.OfflinePackMissing else warning,
    )
  }

  private fun remember(context: LiveContext, sentences: List<LiveSentence>) {
    sentences.forEach { s -> s.vietnamese?.let { context.add(s.en, it) } }
  }
}
