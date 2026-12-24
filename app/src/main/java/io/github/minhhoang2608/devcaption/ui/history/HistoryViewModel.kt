package io.github.minhhoang2608.devcaption.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.domain.HistoryRepository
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
class HistoryViewModel(
  private val repository: HistoryRepository,
  private val clock: Clock,
  private val undoMillis: Long = UNDO_MILLIS,
) : ViewModel() {
  private val query = MutableStateFlow("")
  private val favoritesOnly = MutableStateFlow(false)
  private val deleted = MutableStateFlow<HistoryItem?>(null)
  private var undoTimer: Job? = null

  private val results =
    combine(query, favoritesOnly) { q, f -> q to f }
      .flatMapLatest { (q, f) ->
        repository.observe(q, f).map {
          Results(it, clock.millis(), nothingSaved = it.isEmpty() && q.isBlank() && !f)
        }
      }

  // The query does not wait for its results: the search field would lose fast typing.
  val state: StateFlow<HistoryUiState> =
    combine(query, favoritesOnly, results) { q, f, r ->
        HistoryUiState(q, f, r.items, r.nowMillis, nothingSaved = r.nothingSaved)
      }
      .combine(deleted) { state, item -> state.copy(deleted = item) }
      .stateIn(viewModelScope, whileSubscribed(::nothingSaved), HistoryUiState())

  private fun nothingSaved() = state.value.nothingSaved

  fun onQueryChange(value: String) {
    query.value = value
  }

  fun onFavoritesOnlyChange(value: Boolean) {
    favoritesOnly.value = value
  }

  fun onToggleFavorite(id: Long, favorite: Boolean) {
    viewModelScope.launch { repository.setFavorite(id, favorite) }
  }

  /** Deletes [item] and offers to restore it for [UNDO_MILLIS]; only the last one is offered. */
  fun onDelete(item: HistoryItem) {
    viewModelScope.launch {
      repository.delete(item.id)
      undoTimer?.cancel()
      deleted.value = item
      undoTimer = launch {
        delay(undoMillis)
        deleted.value = null
      }
    }
  }

  fun onUndo() {
    val item = deleted.value ?: return
    undoTimer?.cancel()
    deleted.value = null
    viewModelScope.launch { repository.restore(item) }
  }

  /** [nothingSaved] belongs to the query of these [items], which may not be the shown one yet. */
  private class Results(
    val items: List<HistoryItem>,
    val nowMillis: Long,
    val nothingSaved: Boolean,
  )

  companion object {
    const val UNDO_MILLIS = 5_000L

    fun factory(
      repository: HistoryRepository,
      clock: Clock,
      undoMillis: Long = UNDO_MILLIS,
    ): ViewModelProvider.Factory = viewModelFactory {
      initializer { HistoryViewModel(repository, clock, undoMillis) }
    }
  }
}
