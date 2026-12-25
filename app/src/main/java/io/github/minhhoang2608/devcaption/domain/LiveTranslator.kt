package io.github.minhhoang2608.devcaption.domain

import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

enum class LiveSource {
  Online,
  Offline,
}

/** Why a live translation came from the offline engine. */
enum class LiveWarning {
  OfflinePackMissing,
  NoKey,
  InvalidKey,

  /**
   * The [CaptionQueue] was over the per-minute limit and sent the batch offline. With the limit
   * switched off the batch still tries models that need no slot; this warning stays only when none
   * could run.
   */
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

  /**
   * Same, and while an online reply streams in, reports the Vietnamese text so far per sentence of
   * [batch] (null for a sentence with nothing yet) through [onPartial]. The returned translation is
   * final; a partial text is only for showing early.
   */
  suspend fun translate(
    batch: CaptionBatch,
    context: LiveContext,
    onPartial: (List<String?>) -> Unit,
  ): LiveTranslation = translate(batch, context)
}

/**
 * One LLM call per batch (the [CaptionQueue] already took the rate-limit slot, so the limiter is
 * not asked again), with ML Kit offline as the fallback for every failure. With the per-minute
 * limit off, an Offline batch (no slot for the free first model) still goes through the online
 * chain, so a paid second model is tried without a slot.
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
  /** Wait for the first text of the reply. */
  private val timeoutMillis: Long = 6_000,
  /** Wait for the whole reply once it has started. */
  private val totalTimeoutMillis: Long = 15_000,
  /** Models that kept thinking with thinking off go behind the others. */
  private val thinkingModels: ThinkingModels = ThinkingModels(),
  /** Grants the slot for a retry on a second model; null means no retry. */
  private val rateLimiter: RateLimiter? = null,
  private val latencyLog: LatencyLog = NoLatencyLog,
  private val modelHealth: ModelHealth = NoModelHealth,
) : LiveTranslator {

  override suspend fun translate(batch: CaptionBatch, context: LiveContext): LiveTranslation =
    translate(batch, context) {}

  override suspend fun translate(
    batch: CaptionBatch,
    context: LiveContext,
    onPartial: (List<String?>) -> Unit,
  ): LiveTranslation {
    val table = batch.sentences.map { ShortReplyTable.lookup(it) }
    if (table.all { it == null }) return translateModel(batch, context, onPartial)
    // Short fillers and replies come from the table; only the other sentences reach a model.
    val rest = batch.sentences.filterIndexed { i, _ -> table[i] == null }
    if (rest.isEmpty()) {
      return LiveTranslation(
        batch.sentences.mapIndexed { i, en -> LiveSentence(en, table[i]) },
        LiveSource.Online,
      )
    }
    val restIndexes = table.indices.filter { table[it] == null }
    val inner =
      translateModel(batch.copy(sentences = rest), context) { partial ->
        onPartial(
          List(batch.sentences.size) { i ->
            val j = restIndexes.indexOf(i)
            if (j >= 0) partial.getOrNull(j) else table[i]
          }
        )
      }
    var next = 0
    val merged =
      batch.sentences.mapIndexed { i, en ->
        table[i]?.let { LiveSentence(en, it) } ?: inner.sentences[next++]
      }
    return inner.copy(sentences = merged)
  }

  private suspend fun translateModel(
    batch: CaptionBatch,
    context: LiveContext,
    onPartial: (List<String?>) -> Unit,
  ): LiveTranslation {
    val s = settings.settings.first()
    val warning =
      when {
        s.offlineOnly -> LiveWarning.OfflineOnly
        batch.engine == CaptionEngine.Offline && s.perMinuteLimit -> LiveWarning.PerMinuteLimit
        !keyStore.hasKey(KeyService.OPENROUTER) -> LiveWarning.NoKey
        usageCounter.usage(clock.instant()).remaining <= 0 -> LiveWarning.DailyCap
        else -> {
          val chain = onlineChain(batch, context, s, onPartial)
          chain.translation?.let {
            return it
          }
          chain.warning
        }
      }
    return offlineTranslate(batch, context, warning)
  }

  /** Result of the online attempts: a translation, or the warning for the offline step. */
  private class Chain(val translation: LiveTranslation?, val warning: LiveWarning)

  /**
   * Limit on: one attempt, and a second model only after a chat reply when the limiter grants a
   * slot. Limit off: a paid model needs no slot; a refused free model, a failure or a chat reply
   * moves on to the next model, at most two attempts in total. The warning always comes from the
   * last attempt: a refusal gives PerMinuteLimit, a failure its own warning, a chat reply
   * ModelError.
   */
  private suspend fun onlineChain(
    batch: CaptionBatch,
    context: LiveContext,
    s: AppSettings,
    onPartial: (List<String?>) -> Unit,
  ): Chain {
    val tried = mutableSetOf<String>()
    var warning = LiveWarning.ModelError
    while (tried.size < MAX_ATTEMPTS) {
      val gone = availability.unavailable.first() + tried
      // A model skipped for repeated 4xx waits; when every model is skipped, try them anyway.
      val model =
        thinkingModels.pick(s.models, gone + s.models.filter { modelHealth.isSkipped(it) })
          ?: thinkingModels.pick(s.models, gone)
          ?: break
      val first = tried.isEmpty()
      tried += model
      if (!slotFor(model, s.perMinuteLimit, batch.slotTaken && first)) {
        warning = LiveWarning.PerMinuteLimit
        if (s.perMinuteLimit) break
        continue
      }
      when (val r = tryOnline(batch, context, s.keepTerms, model, onPartial)) {
        is Attempt.Done -> return Chain(r.translation, warning)
        is Attempt.Failed -> {
          warning = r.warning
          if (s.perMinuteLimit || r.warning != LiveWarning.ModelError) break
        }
        Attempt.ChatReply -> warning = LiveWarning.ModelError
      }
    }
    return Chain(null, warning)
  }

  /** Whether the attempt on [model] may go: the queue's slot, no slot needed, or a fresh slot. */
  private fun slotFor(model: String, perMinuteLimit: Boolean, queueTookSlot: Boolean): Boolean =
    queueTookSlot ||
      !takesSlot(model, perMinuteLimit) ||
      (rateLimiter?.tryAcquire(clock.instant()) == true)

  private sealed interface Attempt {
    data class Done(val translation: LiveTranslation) : Attempt

    data class Failed(val warning: LiveWarning = LiveWarning.ModelError) : Attempt

    /** The model chatted instead of translating; the reply is dropped. */
    data object ChatReply : Attempt
  }

  private fun logFailure(model: String, status: Int?, timeout: Boolean) {
    modelHealth.recordFailure(model, status, timeout)
    latencyLog.attemptFailed(FailedAttempt(model, status, FailureReason.classify(status, timeout)))
  }

  private suspend fun tryOnline(
    batch: CaptionBatch,
    context: LiveContext,
    keepTerms: Boolean,
    model: String,
    onPartial: (List<String?>) -> Unit,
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
        streamWithin(prompt, model) { text ->
          val clean = TranslationLabel.stripPartial(masked.text, text)
          onPartial(partialLines(ProtectedSegments.restorePartial(clean, masked.segments), batch))
        }
      } catch (e: TimeoutCancellationException) {
        logFailure(model, null, true)
        return Attempt.Failed(LiveWarning.Timeout)
      } catch (e: FirstTextTimeout) {
        logFailure(model, null, true)
        return Attempt.Failed(LiveWarning.Timeout)
      } catch (e: CancellationException) {
        throw e
      } catch (e: TranslateException) {
        logFailure(model, httpStatusOf(e), e is Timeout)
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
        logFailure(model, null, false)
        return Attempt.Failed()
      }
    modelHealth.recordSuccess(model)
    thinkingModels.report(model, result.reasoningTokens)
    val restored =
      when (
        val r =
          ProtectedSegments.restore(
            TranslationLabel.strip(masked.text, result.text),
            masked.segments,
          )
      ) {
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
    val chatty =
      if (lines.size == batch.sentences.size) {
        sentences.any {
          it.vietnamese?.let { vi -> ReplyGuard.isChatReply(it.en, vi, Direction.EN_VI) } == true
        }
      } else {
        // Line-count mismatch: the whole reply sits on sentence 0, so judge it against the batch.
        restored.isNotBlank() &&
          ReplyGuard.isChatReply(
            batch.sentences.joinToString(" "),
            restored.trim(),
            Direction.EN_VI,
          )
      }
    if (chatty) {
      return Attempt.ChatReply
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

  /**
   * Streams the reply: it fails with [FirstTextTimeout] when no text arrived within
   * [timeoutMillis], and a reply that has started may run up to [totalTimeoutMillis] in total.
   */
  private suspend fun streamWithin(
    prompt: Prompt,
    model: String,
    onText: (String) -> Unit,
  ): TranslateResult =
    withTimeout(totalTimeoutMillis) {
      coroutineScope {
        val started = CompletableDeferred<Unit>()
        val reply = async {
          online.stream(prompt, model) { text ->
            started.complete(Unit)
            onText(text)
          }
        }
        reply.invokeOnCompletion { started.complete(Unit) }
        if (withTimeoutOrNull(timeoutMillis) { started.await() } == null) {
          reply.cancel()
          throw FirstTextTimeout()
        }
        reply.await()
      }
    }

  /** Splits a partial reply into the sentences of [batch], line by line as the final reply. */
  private fun partialLines(text: String, batch: CaptionBatch): List<String?> {
    val n = batch.sentences.size
    if (n == 1) return listOf(text.lines().joinToString(" ") { it.trim() }.trim().ifEmpty { null })
    val lines = text.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
    return List(n) { i ->
      when {
        i < n - 1 -> lines.getOrNull(i)
        lines.size > n -> lines.drop(i).joinToString(" ")
        else -> lines.getOrNull(i)
      }
    }
  }

  private class FirstTextTimeout : Exception()

  private companion object {
    const val MAX_ATTEMPTS = 2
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
