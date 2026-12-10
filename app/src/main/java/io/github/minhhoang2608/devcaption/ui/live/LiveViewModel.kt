package io.github.minhhoang2608.devcaption.ui.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.AppContainer
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveSessionController
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

sealed interface LiveEvent {
  data object RequestMicPermission : LiveEvent
}

class LiveViewModel(private val controller: LiveSessionController) : ViewModel() {
  private val micDenied = MutableStateFlow(false)
  private val tabVisible = MutableStateFlow(true)
  private val _events = Channel<LiveEvent>(Channel.BUFFERED)
  val events = _events.receiveAsFlow()

  val state: StateFlow<LiveUiState> =
    combine(
        controller.state,
        controller.elapsedSeconds,
        controller.audioLevel,
        micDenied,
        tabVisible,
      ) { listen, elapsed, level, denied, visible ->
        LiveUiState(listen, elapsed, level, denied, visible)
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

  fun onVisibilityChanged(visible: Boolean) {
    tabVisible.value = visible
  }

  companion object {
    fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
      initializer { LiveViewModel(container.liveSessionController) }
    }
  }
}
