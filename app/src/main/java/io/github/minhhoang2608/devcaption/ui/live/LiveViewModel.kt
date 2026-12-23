package io.github.minhhoang2608.devcaption.ui.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.AppContainer
import io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.ConnectionState
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveSessionController
import io.github.minhhoang2608.devcaption.domain.LiveWarning
import io.github.minhhoang2608.devcaption.domain.NoSpeakerDirectory
import io.github.minhhoang2608.devcaption.domain.RateLimiter
import io.github.minhhoang2608.devcaption.domain.SettingsRepository
import io.github.minhhoang2608.devcaption.domain.SpeakerDirectory
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailable
import io.github.minhhoang2608.devcaption.domain.UsageCounter
import io.github.minhhoang2608.devcaption.domain.llmCallsLeft
import java.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface LiveEvent {
  data object RequestMicPermission : LiveEvent
}

private data class NetworkState(
  val reconnecting: Boolean,
  val offline: Boolean,
  val engine: ActiveSpeechEngine,
  val error: SpeechUnavailable?,
  val offlineReason: LiveWarning?,
)

class LiveViewModel(
  private val controller: LiveSessionController,
  settings: SettingsRepository,
  private val speakerDirectory: SpeakerDirectory = NoSpeakerDirectory,
  usageCounter: UsageCounter? = null,
  clock: Clock = Clock.systemUTC(),
  rateLimiter: RateLimiter? = null,
) : ViewModel() {
  private val settingsRepository = settings
  private val micDenied = MutableStateFlow(false)
  private val tabVisible = MutableStateFlow(true)
  private val _events = Channel<LiveEvent>(Channel.BUFFERED)
  val events = _events.receiveAsFlow()

  /**
   * The microphone level, kept out of [state]: the recorder reports it every 100 ms, and only the
   * level bar reads it, so a new level does not rebuild the whole screen state.
   */
  val audioLevel: StateFlow<Float> = controller.audioLevel

  private val base =
    combine(controller.state, controller.elapsedSeconds, micDenied, tabVisible) {
      listen,
      elapsed,
      denied,
      visible ->
      LiveUiState(listen, elapsed, denied, visible)
    }

  private val network =
    combine(
      controller.connection,
      controller.usingOffline,
      controller.activeEngine,
      controller.speechError,
      controller.offlineReason,
    ) { conn, offline, engine, error, reason ->
      NetworkState(conn is ConnectionState.Reconnecting, offline, engine, error, reason)
    }

  private val withSettings =
    combine(base, controller.captions, settings.settings.onStart { emit(AppSettings()) }) {
      ui,
      captions,
      s ->
      ui.copy(
        captions = captions,
        captionSizeViSp = s.captionSizeViSp,
        captionSizeEnSp = s.captionSizeEnSp,
        showLatency = s.showLatency,
      )
    }

  /** Refreshed on start, after each caption batch and when the daily cap changes. */
  @OptIn(ExperimentalCoroutinesApi::class)
  private val remaining: Flow<Int?> =
    if (usageCounter == null) {
      flowOf(null)
    } else {
      merge(
          flowOf(Unit),
          controller.captions.map {},
          settings.settings.map {},
          controller.state.map {},
        )
        .mapLatest { usageCounter.usage(clock.instant()).remaining }
    }

  private val windowLeft: Flow<Int?> =
    if (rateLimiter == null) flowOf(null) else llmCallsLeft(rateLimiter, clock)

  private val meters =
    combine(remaining.onStart { emit(null) }, windowLeft.onStart { emit(null) }) { daily, window ->
      daily to window
    }

  val state: StateFlow<LiveUiState> =
    combine(withSettings, network, controller.selfSpeaking, speakerDirectory.speakers, meters) {
        ui,
        net,
        self,
        speakers,
        m ->
        ui.copy(
          remainingLlmCalls = m.first,
          llmCallsLeft = m.second,
          speakers = speakers,
          reconnecting = net.reconnecting,
          usingOffline = net.offline,
          offlineReason = net.offlineReason,
          activeEngine = net.engine,
          speechError = net.error,
          selfSpeaking = self,
        )
      }
      .stateIn(viewModelScope, SharingStarted.Eagerly, LiveUiState())

  fun onStartStop(hasPermission: Boolean) {
    when (controller.state.value) {
      ListenState.Listening,
      ListenState.Paused -> controller.stop()
      ListenState.Idle ->
        if (hasPermission) controller.start() else _events.trySend(LiveEvent.RequestMicPermission)
    }
  }

  fun onPermissionResult(granted: Boolean) {
    if (granted) {
      micDenied.value = false
      controller.start()
    } else {
      micDenied.value = true
    }
  }

  /** On resume: a grant made in system settings clears the explanation; never auto-starts. */
  fun onPermissionChecked(granted: Boolean) {
    if (granted) micDenied.update { false }
  }

  /** Press-and-hold "Tôi đang nói": only meaningful while listening. */
  fun onSelfSpeaking(active: Boolean) {
    if (active && controller.state.value != ListenState.Listening) return
    controller.setSelfSpeaking(active)
  }

  /** Saves the speaker dialog: a blank [name] restores "Người N"; [isMe] hides their captions. */
  fun onSpeakerEdited(index: Int, name: String, isMe: Boolean) {
    speakerDirectory.rename(index, name)
    speakerDirectory.setMe(index, isMe)
  }

  /** Writes the shared caption size (Cài đặt reads the same value); clamped to 16–32. */
  fun onCaptionSize(sp: Int) {
    viewModelScope.launch {
      settingsRepository.setCaptionSizeViSp(sp.coerceIn(AppSettings.CAPTION_SIZE_RANGE))
    }
  }

  fun onVisibilityChanged(visible: Boolean) {
    tabVisible.value = visible
  }

  companion object {
    fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
      initializer {
        LiveViewModel(
          container.liveSessionController,
          container.settingsRepository,
          container.speakerDirectory,
          container.usageCounter,
          container.clock,
          container.rateLimiter,
        )
      }
    }
  }
}
