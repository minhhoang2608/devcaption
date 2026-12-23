package io.github.minhhoang2608.devcaption.domain

/** One row of the session list. [llmCalls] and [offlineCalls] are derived from segment engines. */
data class SessionSummary(
  val id: Long,
  val title: String,
  val startedAtMillis: Long,
  val durationSec: Int,
  val llmCalls: Int,
  val offlineCalls: Int,
  /** Distinct `speakerIndex` values among the session's segments. */
  val speakerCount: Int = 0,
)

/** One speaker turn of a transcript. [engine] is null while the translation is pending. */
data class TranscriptSegment(
  val id: Long,
  val sessionId: Long,
  val speakerIndex: Int,
  val startMs: Long,
  val textEn: String,
  val textVi: String?,
  val engine: CaptionSource?,
)

data class SessionDetail(val summary: SessionSummary, val segments: List<TranscriptSegment>)
