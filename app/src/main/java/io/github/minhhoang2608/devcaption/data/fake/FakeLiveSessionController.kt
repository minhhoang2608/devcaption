package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveSessionController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** In-memory state machine for UI work and E2E. Calls that don't fit the state are no-ops. */
class FakeLiveSessionController(
  private val scope: CoroutineScope,
  private val script: List<Caption> = DEFAULT_CAPTIONS,
  private val captionIntervalSec: Int = 2,
) : LiveSessionController {
  private val _state = MutableStateFlow(ListenState.Idle)
  private val _elapsed = MutableStateFlow(0)
  private val _level = MutableStateFlow(0f)
  private val _captions = MutableStateFlow<List<Caption>>(emptyList())
  private val _selfSpeaking = MutableStateFlow(false)
  private var ticker: Job? = null
  private var next = 0

  override val state: StateFlow<ListenState> = _state
  override val elapsedSeconds: StateFlow<Int> = _elapsed
  override val audioLevel: StateFlow<Float> = _level
  override val captions: StateFlow<List<Caption>> = _captions

  override val selfSpeaking: StateFlow<Boolean> = _selfSpeaking

  override fun setSelfSpeaking(active: Boolean) {
    if (_state.value != ListenState.Listening) return
    _selfSpeaking.value = active
    _level.value = if (active) 0f else LEVEL
  }

  override fun start() {
    if (_state.value != ListenState.Idle) return
    _state.value = ListenState.Listening
    _elapsed.value = 0
    _level.value = LEVEL
    _captions.value = emptyList()
    next = 0
    launchTicker()
  }

  override fun pause() {
    if (_state.value != ListenState.Listening) return
    ticker?.cancel()
    _selfSpeaking.value = false
    _state.value = ListenState.Paused
    _level.value = 0f
  }

  override fun resume() {
    if (_state.value != ListenState.Paused) return
    _state.value = ListenState.Listening
    _level.value = LEVEL
    launchTicker()
  }

  override fun stop() {
    ticker?.cancel()
    _selfSpeaking.value = false
    _state.value = ListenState.Idle
    _elapsed.value = 0
    _level.value = 0f
  }

  private fun launchTicker() {
    ticker?.cancel()
    ticker =
      scope.launch {
        while (true) {
          delay(1000)
          _elapsed.value += 1
          if (_elapsed.value % captionIntervalSec == 0 && next < script.size) {
            _captions.value = _captions.value + script[next++]
          }
        }
      }
  }

  companion object {
    private const val LEVEL = 0.6f

    val DEFAULT_CAPTIONS =
      listOf(
        Caption(
          1,
          0,
          "Can we move the release to Thursday?",
          "Chúng ta dời bản phát hành sang thứ Năm được không?",
          CaptionSource.Online,
          false,
        ),
        Caption(
          2,
          1,
          "Sure, Thursday works for me.",
          "Được, thứ Năm thì tôi ổn.",
          CaptionSource.Online,
          false,
        ),
      )
  }
}
