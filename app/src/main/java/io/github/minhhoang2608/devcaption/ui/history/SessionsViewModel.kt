package io.github.minhhoang2608.devcaption.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class SessionsViewModel(private val repository: SessionRepository) : ViewModel() {
  private val query = MutableStateFlow("")

  val state: StateFlow<SessionsUiState> =
    // The query does not wait for its results: the search field would lose fast typing.
    combine(query, query.flatMapLatest { repository.sessions(it) }) { q, sessions ->
        SessionsUiState(query = q, sessions = sessions)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SessionsUiState())

  fun onQueryChange(value: String) {
    query.value = value
  }

  fun onRename(id: Long, title: String) {
    val trimmed = title.trim()
    if (trimmed.isEmpty()) return
    viewModelScope.launch { repository.renameSession(id, trimmed) }
  }

  companion object {
    fun factory(repository: SessionRepository): ViewModelProvider.Factory = viewModelFactory {
      initializer { SessionsViewModel(repository) }
    }
  }
}
