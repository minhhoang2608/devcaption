package io.github.minhhoang2608.devcaption.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.domain.HistoryRepository
import java.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(private val repository: HistoryRepository, private val clock: Clock) :
  ViewModel() {
  private val query = MutableStateFlow("")
  private val favoritesOnly = MutableStateFlow(false)

  private val results =
    combine(query, favoritesOnly) { q, f -> q to f }
      .flatMapLatest { (q, f) -> repository.observe(q, f) }
      .map { it to clock.millis() }

  // The query does not wait for its results: the search field would lose fast typing.
  val state: StateFlow<HistoryUiState> =
    combine(query, favoritesOnly, results) { q, f, (items, now) ->
        HistoryUiState(query = q, favoritesOnly = f, items = items, nowMillis = now)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

  fun onQueryChange(value: String) {
    query.value = value
  }

  fun onFavoritesOnlyChange(value: Boolean) {
    favoritesOnly.value = value
  }

  fun onToggleFavorite(id: Long, favorite: Boolean) {
    viewModelScope.launch { repository.setFavorite(id, favorite) }
  }

  fun onDelete(id: Long) {
    viewModelScope.launch { repository.delete(id) }
  }

  companion object {
    fun factory(repository: HistoryRepository, clock: Clock): ViewModelProvider.Factory =
      viewModelFactory {
        initializer { HistoryViewModel(repository, clock) }
      }
  }
}
