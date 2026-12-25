package io.github.minhhoang2608.devcaption.domain

/** Timing of one translation reply that filled in a live card. */
data class LatencyEntry(
  val cardId: Long,
  /** Which send of the card this reply answers, from 1. */
  val send: Int,
  /** From this send of the card to its reply. */
  val waitMs: Long,
  /** From the card first showing to its first Vietnamese text; null for later sends. */
  val firstMs: Long?,
  val source: CaptionSource,
  val model: String?,
  val reason: LiveWarning?,
  /** Translation requests still running after this one. */
  val inflight: Int,
  /** Cards sent for translation in the last 60 seconds. */
  val sendsLastMin: Int,
  /** Prompt size of the online request; null offline or when the model did not report it. */
  val promptTokens: Int? = null,
  /** Thinking tokens of the online request; null when the model did not report them. */
  val reasoningTokens: Int? = null,
  /** From this send of the card to the first streamed text; null when nothing streamed. */
  val firstTextMs: Long? = null,
) {
  /** One log line with timings and engine only, never the caption text. */
  fun line(): String =
    "card=$cardId send=$send wait=${waitMs}ms first_token=${firstTextMs.ms()} " +
      "first=${firstMs.ms()} " +
      "source=${source.name.lowercase()} model=${model ?: "-"} reason=${reason?.name ?: "-"} " +
      "inflight=$inflight sends_last_min=$sendsLastMin prompt_tokens=${promptTokens ?: "-"} " +
      "reasoning_tokens=${reasoningTokens ?: "-"}"
}

/** Receives the timing of every live translation reply (logcat on a device). */
fun interface LatencyLog {
  fun reply(entry: LatencyEntry)

  /** A failed online attempt: model, status and a fixed reason only. */
  fun attemptFailed(attempt: FailedAttempt) = Unit
}

/** One failed online caption attempt. Holds no text, key or response body by construction. */
data class FailedAttempt(val model: String, val status: Int?, val reason: FailureReason) {
  fun line(): String = "failed model=$model status=${status ?: "-"} reason=${reason.code}"
}

object NoLatencyLog : LatencyLog {
  override fun reply(entry: LatencyEntry) = Unit
}

private fun Long?.ms(): String = this?.let { "${it}ms" } ?: "-"
