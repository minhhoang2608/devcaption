package io.github.minhhoang2608.devcaption.domain

import java.time.Clock
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch

/**
 * Records one live session into a [SessionRepository]: final captions become segments, and their
 * translations are written when they arrive. Every write is durable when it returns, so a killed
 * process keeps what was captured so far. Call [observe] from one coroutine at a time.
 */
class SessionRecorder(
  private val repository: SessionRepository,
  private val clock: Clock,
  private val speakers: StateFlow<Map<Int, SpeakerInfo>> = MutableStateFlow(emptyMap()),
  private val titleFor: (Long) -> String,
) {
  /** The session that [start] created or [continueSession] took over; 0 before the first one. */
  var sessionId: Long = 0
    private set

  private var startedAt: Long = 0

  // Time recorded by earlier runs of this session, and when the current run began.
  private var earlierMs: Long = 0
  private var runStartedAt: Long = 0
  private var running = false
  private val segmentIds = mutableMapOf<Long, Long>()
  private val storedEnglish = mutableMapOf<Long, String>()
  private val storedVietnamese = mutableMapOf<Long, String>()
  private val savedSpeakers = mutableMapOf<Int, SpeakerInfo>()
  private val seenSpeakers = mutableSetOf<Int>()

  /** Creates a new session; resets all state of any previous one. */
  suspend fun start() {
    segmentIds.clear()
    storedEnglish.clear()
    storedVietnamese.clear()
    savedSpeakers.clear()
    seenSpeakers.clear()
    startedAt = clock.millis()
    earlierMs = 0
    runStartedAt = startedAt
    running = true
    sessionId = repository.startSession(startedAt)
    repository.renameSession(sessionId, titleFor(startedAt))
  }

  /**
   * Appends to the stored session [id] instead of creating one: the title stays, time goes on from
   * [durationSec], and [savedSpeakers] (already stored) are not written again.
   */
  fun continueSession(id: Long, durationSec: Int, stored: Map<Int, SpeakerInfo> = emptyMap()) {
    segmentIds.clear()
    storedEnglish.clear()
    storedVietnamese.clear()
    savedSpeakers.clear()
    seenSpeakers.clear()
    savedSpeakers.putAll(stored)
    sessionId = id
    startedAt = clock.millis()
    earlierMs = durationSec * 1000L
    runStartedAt = startedAt
    running = true
  }

  /**
   * Continues the run after [stop]: new segments go to the same session, and the time between
   * [stop] and this call does not count toward its duration.
   */
  fun resume() {
    if (running) return
    runStartedAt = clock.millis()
    running = true
  }

  private fun elapsedMs() = earlierMs + (if (running) clock.millis() - runStartedAt else 0L)

  /**
   * Collects [captions] until they end or this is cancelled. After [stop] late translations are
   * still stored, but speaker changes are not: the directory is reset for the next session. Interim
   * captions are never stored. Pass the full list (including "Tôi" speakers hidden from the live
   * view) so their finals reach the transcript. Speaker changes are also ignored from the moment
   * [ownsSpeakers] is false, for a reset that comes before [stop].
   */
  suspend fun observe(captions: Flow<List<Caption>>, ownsSpeakers: () -> Boolean = { true }) =
    coroutineScope {
      val names = launch {
        speakers.takeWhile { running && ownsSpeakers() }.collect { writeSpeakers(it) }
      }
      captions.collect { list -> list.filterNot { it.isInterim }.forEach { record(it) } }
      names.cancel()
    }

  /** Writes every speaker whose info changed since the last write, including removed ones. */
  private suspend fun writeSpeakers(current: Map<Int, SpeakerInfo>) {
    // A continued session's stored speakers count as removed only after the live directory has had
    // them once, so a directory that is still loading never erases them.
    seenSpeakers += current.keys
    for (index in (current.keys + savedSpeakers.keys.filter { it in seenSpeakers }).toSortedSet()) {
      val info = current[index] ?: SpeakerInfo()
      val previous = savedSpeakers[index]
      if (previous == info || (previous == null && info == SpeakerInfo())) continue
      repository.saveSpeaker(sessionId, index, info)
      savedSpeakers[index] = info
    }
  }

  private suspend fun record(caption: Caption) {
    var segmentId = segmentIds[caption.id]
    if (segmentId == null) {
      segmentId =
        repository.appendSegment(
          sessionId,
          TranscriptSegment(
            id = 0,
            sessionId = sessionId,
            speakerIndex = caption.speakerIndex,
            startMs = elapsedMs(),
            textEn = caption.english,
            textVi = null,
            engine = null,
          ),
        )
      segmentIds[caption.id] = segmentId
      storedEnglish[caption.id] = caption.english
    } else if (storedEnglish[caption.id] != caption.english) {
      // A live card takes more words after a pause; keep the transcript in step with it.
      repository.updateSegmentEnglish(segmentId, caption.english)
      storedEnglish[caption.id] = caption.english
    }
    val vi = caption.vietnamese
    val source = caption.source
    if (vi != null && source != null && storedVietnamese[caption.id] != vi) {
      repository.updateSegmentTranslation(segmentId, vi, source)
      storedVietnamese[caption.id] = vi
    }
  }

  /** Stores the duration: wall-clock time since [start], without the time it was stopped. */
  suspend fun stop() {
    earlierMs = elapsedMs()
    running = false
    repository.finishSession(sessionId, (earlierMs / 1000).toInt())
  }
}
