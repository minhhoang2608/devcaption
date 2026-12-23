package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch

/**
 * Starts a [SessionRecorder] when listening begins (Idle to Listening) and stops it when the state
 * returns to Idle. Pausing keeps the same session, and so does listening again while
 * [sessionNumber] is unchanged: the recorder resumes and its segments go to the same session. Does
 * not change the caption list.
 *
 * The last sentence is often still being translated when the session stops. The recorder therefore
 * goes on reading [captions] after the stop, until another session begins; [sessionNumber] must
 * change before the captions of that session arrive. [scope] must run one coroutine at a time,
 * because a [SessionRecorder] is not thread-safe.
 */
class SessionRecordingObserver(
  private val state: StateFlow<ListenState>,
  private val captions: Flow<List<Caption>>,
  private val sessionNumber: StateFlow<Int>,
  private val continuedSessionId: StateFlow<Long?>,
  private val sessions: SessionRepository,
  private val recorderFactory: () -> SessionRecorder,
  private val scope: CoroutineScope,
) {
  private var started = false

  // Never makes the recorder wait for a slow reader; only the newest stop matters.
  private val _savedSessions =
    MutableSharedFlow<Long>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

  /**
   * The id of a session each time it has been stopped and its duration is stored. A session without
   * any caption is left out.
   */
  val savedSessions: SharedFlow<Long> = _savedSessions.asSharedFlow()

  fun start() {
    if (started) return
    started = true
    scope.launch {
      var recorder: SessionRecorder? = null
      var recordedNumber = 0
      var observing: Job? = null
      var previous = ListenState.Idle
      state.collect { now ->
        if (previous == ListenState.Idle && now != ListenState.Idle) {
          val number = sessionNumber.value
          val kept = recorder?.takeIf { number == recordedNumber }
          val r =
            if (kept != null) {
              // One reader per recorder, or a caption could be stored twice.
              observing?.cancelAndJoin()
              kept.also { it.resume() }
            } else {
              val continued = continuedSessionId.value
              recorderFactory().also { rec ->
                if (continued == null) {
                  rec.start()
                } else {
                  val detail = sessions.session(continued).first()
                  rec.continueSession(
                    continued,
                    detail?.summary?.durationSec ?: 0,
                    sessions.speakers(continued).first(),
                  )
                }
              }
            }
          recorder = r
          recordedNumber = number
          val own = sessionNumber.value
          observing = launch { r.observe(captions.takeWhile { sessionNumber.value == own }) }
        } else if (now == ListenState.Idle && previous != ListenState.Idle) {
          recorder?.let {
            it.stop()
            val saved = sessions.session(it.sessionId).first()
            if (saved != null && saved.segments.isNotEmpty()) _savedSessions.tryEmit(it.sessionId)
          }
        }
        previous = now
      }
    }
  }
}
