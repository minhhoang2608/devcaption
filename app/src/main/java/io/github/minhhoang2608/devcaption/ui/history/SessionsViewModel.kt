package io.github.minhhoang2608.devcaption.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import java.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class SessionsViewModel(private val repository: SessionRepository, private val clock: Clock) :
  ViewModel() {
  private val query = MutableStateFlow("")

  private val results =
    query.flatMapLatest { q ->
      repository.sessions(q).map {
        Results(it, clock.millis(), nothingSaved = it.isEmpty() && q.isBlank())
      }
    }

  // The query does not wait for its results: the search field would lose fast typing.
  val state: StateFlow<SessionsUiState> =
    combine(query, results) { q, r -> SessionsUiState(q, r.sessions, r.nowMillis, r.nothingSaved) }
      .stateIn(viewModelScope, whileSubscribed(::nothingSaved), SessionsUiState())

  private fun nothingSaved() = state.value.nothingSaved

  fun onQueryChange(value: String) {
    query.value = value
  }

  /**
   * [nothingSaved] belongs to the query of these [sessions], which may not be the shown one yet.
   */
  private class Results(
    val sessions: List<SessionSummary>,
    val nowMillis: Long,
    val nothingSaved: Boolean,
  )

  companion object {
    fun factory(repository: SessionRepository, clock: Clock): ViewModelProvider.Factory =
      viewModelFactory {
        initializer { SessionsViewModel(repository, clock) }
      }
  }
}
