package io.github.minhhoang2608.devcaption.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.domain.SessionDeletion
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import java.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class SessionsViewModel(
  private val repository: SessionRepository,
  private val clock: Clock,
  private val deletion: SessionDeletion,
  private val recordingSessionId: StateFlow<Long?>,
  private val undoMillis: Long = HistoryViewModel.UNDO_MILLIS,
) : ViewModel() {
  private val query = MutableStateFlow("")
  private val deleted = MutableStateFlow<Long?>(null)
  private var undoTimer: Job? = null

  private val results =
    query.flatMapLatest { q ->
      repository.sessions(q).map {
        Results(it, clock.millis(), nothingSaved = it.isEmpty() && q.isBlank())
      }
    }

  // The query does not wait for its results: the search field would lose fast typing.
  val state: StateFlow<SessionsUiState> =
    combine(query, results, deleted, recordingSessionId) { q, r, d, rec ->
        SessionsUiState(
          q,
          r.sessions,
          r.nowMillis,
          r.nothingSaved,
          deletedId = d,
          recordingId = rec,
        )
      }
      .stateIn(viewModelScope, whileSubscribed(::nothingSaved), SessionsUiState())

  private fun nothingSaved() = state.value.nothingSaved

  fun onQueryChange(value: String) {
    query.value = value
  }

  /** Hides [id] and offers to undo for [undoMillis]; only the newest delete is offered. */
  fun onDelete(id: Long) {
    // A second hide of the pending id would commit it at once and lose the undo.
    if (id == deleted.value) return
    viewModelScope.launch {
      if (!deletion.hide(id)) return@launch
      undoTimer?.cancel()
      deleted.value = id
      undoTimer = launch {
        delay(undoMillis)
        deleted.value = null
      }
    }
  }

  fun onUndo() {
    val id = deleted.value ?: return
    undoTimer?.cancel()
    deleted.value = null
    viewModelScope.launch { deletion.undo(id) }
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
    fun factory(
      repository: SessionRepository,
      clock: Clock,
      deletion: SessionDeletion,
      recordingSessionId: StateFlow<Long?>,
      undoMillis: Long = HistoryViewModel.UNDO_MILLIS,
    ): ViewModelProvider.Factory = viewModelFactory {
      initializer { SessionsViewModel(repository, clock, deletion, recordingSessionId, undoMillis) }
    }
  }
}
