package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.flow.Flow

/** Storage of live-caption sessions and their transcripts. */
interface SessionRepository {
  /**
   * Sessions newest first (startedAtMillis descending, ties by id descending). A blank [query]
   * lists all; otherwise the folded query must be contained in the folded title or in the folded
   * English or Vietnamese text of any segment. Emits again on every change.
   *
   * Note for the Room implementation: FTS4 does not fold diacritics, so store folded columns or
   * post-filter to match this contract (same as [HistoryRepository]).
   */
  fun sessions(query: String): Flow<List<SessionSummary>>

  /** The newest session (startedAtMillis, ties by id); null when there are none. */
  val latestSession: Flow<SessionSummary?>

  /** Session with its segments sorted by startMs (ties by id); emits null when missing. */
  fun session(id: Long): Flow<SessionDetail?>

  /** Segments of session [id] whose folded English or Vietnamese text contains the folded query. */
  fun searchSegments(id: Long, query: String): Flow<List<TranscriptSegment>>

  /** Creates a session with an empty title and zero duration; the caller renames it. */
  suspend fun startSession(startedAtMillis: Long): Long

  /**
   * Adds [segment] to session [sessionId] with a fresh id (id and sessionId on [segment] are
   * ignored) and returns that id.
   */
  suspend fun appendSegment(sessionId: Long, segment: TranscriptSegment): Long

  /**
   * Replaces the English text of a segment (a live card grew after it was saved). Does nothing for
   * an unknown id.
   */
  suspend fun updateSegmentEnglish(segmentId: Long, textEn: String)

  /** Sets the Vietnamese text and engine of a segment. Does nothing for an unknown id. */
  suspend fun updateSegmentTranslation(segmentId: Long, textVi: String, engine: CaptionSource)

  suspend fun finishSession(id: Long, durationSec: Int)

  suspend fun renameSession(id: Long, title: String)

  /** Speaker names and "Tôi" flags of session [id], keyed by speaker index. */
  fun speakers(sessionId: Long): Flow<Map<Int, SpeakerInfo>>

  /**
   * Stores [info] for speaker [index] of session [sessionId]. The name is trimmed and stored as
   * null when blank. An unknown session does nothing.
   */
  suspend fun saveSpeaker(sessionId: Long, index: Int, info: SpeakerInfo)

  /**
   * The summary of session [id]: [SessionSummaryState.NONE] when it has none, null for an unknown
   * session.
   */
  fun observeSummary(id: Long): Flow<SessionSummaryState?>

  /** Marks the summary as being generated. Keeps the previous text, clears the error. */
  suspend fun setSummaryPending(id: Long)

  /** Stores [text] as the ready summary. */
  suspend fun saveSummary(id: Long, text: String)

  /** Marks the summary as failed with [reason]. Keeps the previous text. */
  suspend fun saveSummaryFailure(id: Long, reason: SummaryFailure)

  /** Removes the session, its segments, its speakers and its summary. */
  suspend fun deleteSession(id: Long)
}
