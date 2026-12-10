package io.github.minhhoang2608.devcaption.ui.keys

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface KeyGateState {
  data object Loading : KeyGateState

  data object Ready : KeyGateState

  data class Missing(val missing: Set<KeyService>) : KeyGateState
}

/** Tells whether every key a screen needs is saved. Call [refresh] after returning from Cài đặt. */
class KeyGateViewModel(private val keyStore: KeyStore, private val required: Set<KeyService>) :
  ViewModel() {
  private val _state = MutableStateFlow<KeyGateState>(KeyGateState.Loading)
  val state: StateFlow<KeyGateState> = _state.asStateFlow()

  init {
    refresh()
  }

  fun refresh() {
    viewModelScope.launch {
      val missing = required.filterNot { keyStore.hasKey(it) }.toSet()
      _state.value = if (missing.isEmpty()) KeyGateState.Ready else KeyGateState.Missing(missing)
    }
  }
}
