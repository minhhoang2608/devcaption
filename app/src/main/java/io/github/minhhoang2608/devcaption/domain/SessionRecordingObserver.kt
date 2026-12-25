package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

/**
 * Starts a [SessionRecorder] when listening begins (Idle to Listening) and stops it when the state
 * returns to Idle or [sessionNumber] shows that another session has begun. Pausing keeps the same
 * session, and so does listening again while [sessionNumber] is unchanged: the recorder resumes and
 * its segments go to the same session. Does not change the caption list.
 *
 * The last sentence is often still being translated when the session stops, even when another
 * session has begun by then. The recorder therefore reads [captionsOf] its own session number until
 * that flow completes (the session is stopped and its last reply is in). [scope] must run one
 * coroutine at a time, because a [SessionRecorder] is not thread-safe.
 */
class SessionRecordingObserver(
  private val state: StateFlow<ListenState>,
  private val captionsOf: (Int) -> Flow<List<Caption>>,
  private val sessionNumber: StateFlow<Int>,
  private val continuedSessionId: StateFlow<Long?>,
  private val sessions: SessionRepository,
  private val recorderFactory: () -> SessionRecorder,
  private val scope: CoroutineScope,
  /** Called directly (never dropped) for each saved session with captions; must only launch. */
  private val onSessionSaved: (Long) -> Unit = {},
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

  private val _recordingSessionId = MutableStateFlow<Long?>(null)

  /**
   * The id of the session being recorded: set once the recorder has its session (new or continued),
   * null after it stops. A paused session still counts as recording.
   */
  val recordingSessionId: StateFlow<Long?> = _recordingSessionId.asStateFlow()

  fun start() {
    if (started) return
    started = true
    scope.launch {
      var recorder: SessionRecorder? = null
      var recordedNumber = 0
      var recording = false
      var observing: Job? = null
      // StateFlow skips values, so a quick stop and start may show only as a new session number.
      // The buffer keeps what happens while the database is busy.
      merge(state.map {}, sessionNumber.map {})
        .map { moment() }
        .buffer(Channel.UNLIMITED)
        .collect { now ->
          val listening = now.state != ListenState.Idle
          val old = recorder
          if (old != null && recording && !(listening && now.number == recordedNumber)) {
            recording = false
            _recordingSessionId.value = null
            old.stop()
            val saved = sessions.session(old.sessionId).first()
            if (saved != null && saved.segments.isNotEmpty()) {
              _savedSessions.tryEmit(old.sessionId)
              onSessionSaved(old.sessionId)
            }
          }
          if (listening && !recording) {
            val r =
              if (old != null && now.number == recordedNumber) {
                // One reader per recorder, or a caption could be stored twice.
                observing?.cancelAndJoin()
                old.also { it.resume() }
              } else {
                newRecorder(now.continuedId)
              }
            recorder = r
            _recordingSessionId.value = r.sessionId
            recordedNumber = now.number
            recording = true
            // The number read before the setup: another session may have begun meanwhile.
            observing = launch { observe(r, now.number) }
          }
        }
    }
  }

  private class Moment(val state: ListenState, val number: Int, val continuedId: Long?)

  /** Reads the state first: a session's number and continued id are set before it listens. */
  private fun moment(): Moment {
    val listen = state.value
    return Moment(listen, sessionNumber.value, continuedSessionId.value)
  }

  private suspend fun newRecorder(continuedId: Long?): SessionRecorder {
    val recorder = recorderFactory()
    if (continuedId == null) {
      recorder.start()
    } else {
      val detail = sessions.session(continuedId).first()
      recorder.continueSession(
        continuedId,
        detail?.summary?.durationSec ?: 0,
        sessions.speakers(continuedId).first(),
      )
    }
    return recorder
  }

  private suspend fun observe(recorder: SessionRecorder, number: Int) =
    recorder.observe(captionsOf(number)) {
      // The next start resets the speakers after the stop and before the number changes.
      state.value != ListenState.Idle && sessionNumber.value == number
    }
}
