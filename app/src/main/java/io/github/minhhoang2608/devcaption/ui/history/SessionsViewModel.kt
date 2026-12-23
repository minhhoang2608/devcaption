package io.github.minhhoang2608.devcaption.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import java.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class SessionsViewModel(private val repository: SessionRepository, private val clock: Clock) :
  ViewModel() {
  private val query = MutableStateFlow("")

  val state: StateFlow<SessionsUiState> =
    // The query does not wait for its results: the search field would lose fast typing.
    combine(query, query.flatMapLatest { repository.sessions(it) }.map { it to clock.millis() }) {
        q,
        (sessions, now) ->
        SessionsUiState(query = q, sessions = sessions, nowMillis = now)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SessionsUiState())

  fun onQueryChange(value: String) {
    query.value = value
  }

  companion object {
    fun factory(repository: SessionRepository, clock: Clock): ViewModelProvider.Factory =
      viewModelFactory {
        initializer { SessionsViewModel(repository, clock) }
      }
  }
}
