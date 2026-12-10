package io.github.minhhoang2608.devcaption.ui.history

import io.github.minhhoang2608.devcaption.domain.HistoryItem

data class HistoryUiState(
  val query: String = "",
  val favoritesOnly: Boolean = false,
  val items: List<HistoryItem> = emptyList(),
)
