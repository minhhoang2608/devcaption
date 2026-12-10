package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Starts a [SessionRecorder] when listening begins (Idle to Listening) and stops it when the state
 * returns to Idle. Pausing keeps the same session. Does not change the caption list.
 */
class SessionRecordingObserver(
  private val state: StateFlow<ListenState>,
  private val captions: Flow<List<Caption>>,
  private val recorderFactory: () -> SessionRecorder,
  private val scope: CoroutineScope,
) {
  private var started = false

  fun start() {
    if (started) return
    started = true
    scope.launch {
      var recorder: SessionRecorder? = null
      var observing: Job? = null
      var previous = ListenState.Idle
      state.collect { now ->
        if (previous == ListenState.Idle && now != ListenState.Idle) {
          val r = recorderFactory()
          recorder = r
          r.start()
          observing = launch { r.observe(captions) }
        } else if (now == ListenState.Idle && previous != ListenState.Idle) {
          observing?.cancel()
          observing = null
          recorder?.stop()
          recorder = null
        }
        previous = now
      }
    }
  }
}
