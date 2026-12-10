package io.github.minhhoang2608.devcaption.data.live

import io.github.minhhoang2608.devcaption.data.audio.AudioSource
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveServiceLauncher
import io.github.minhhoang2608.devcaption.domain.LiveSessionController
import io.github.minhhoang2608.devcaption.domain.SpeechEngine
import io.github.minhhoang2608.devcaption.domain.rms
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * Microphone-backed session. Captions are produced by a later ticket, so [captions] stays empty.
 */
class RealLiveSessionController(
  private val audio: AudioSource,
  private val speech: SpeechEngine,
  private val launcher: LiveServiceLauncher,
  private val scope: CoroutineScope,
) : LiveSessionController {
  private val _state = MutableStateFlow(ListenState.Idle)
  private val _elapsed = MutableStateFlow(0)
  private val _level = MutableStateFlow(0f)
  private val _captions = MutableStateFlow<List<Caption>>(emptyList())
  private var timer: Job? = null
  private var session: Job? = null

  override val state: StateFlow<ListenState> = _state
  override val elapsedSeconds: StateFlow<Int> = _elapsed
  override val audioLevel: StateFlow<Float> = _level
  override val captions: StateFlow<List<Caption>> = _captions

  override fun start() {
    if (_state.value != ListenState.Idle) return
    _state.value = ListenState.Listening
    _elapsed.value = 0
    launcher.startService()
    launchTimer()
    session =
      scope.launch {
        speech
          .events(
            audio
              .frames()
              .onEach { _level.value = if (_state.value == ListenState.Listening) rms(it) else 0f }
              .filter { _state.value == ListenState.Listening }
          )
          .collect {}
      }
  }

  override fun pause() {
    if (_state.value != ListenState.Listening) return
    timer?.cancel()
    _state.value = ListenState.Paused
    _level.value = 0f
  }

  override fun resume() {
    if (_state.value != ListenState.Paused) return
    _state.value = ListenState.Listening
    launchTimer()
  }

  override fun stop() {
    timer?.cancel()
    session?.cancel()
    timer = null
    session = null
    speech.close()
    _state.value = ListenState.Idle
    _elapsed.value = 0
    _level.value = 0f
    launcher.stopService()
  }

  private fun launchTimer() {
    timer?.cancel()
    timer =
      scope.launch {
        while (true) {
          delay(1000)
          _elapsed.value += 1
        }
      }
  }
}
