package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Starts a [SessionRecorder] when listening begins (Idle to Listening) and stops it when the state
 * returns to Idle. Pausing keeps the same session, and so does listening again while
 * [sessionNumber] is unchanged: the recorder resumes and its segments go to the same session. Does
 * not change the caption list.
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
          observing = launch { r.observe(captions) }
        } else if (now == ListenState.Idle && previous != ListenState.Idle) {
          observing?.cancel()
          observing = null
          recorder?.stop()
        }
        previous = now
      }
    }
  }
}
