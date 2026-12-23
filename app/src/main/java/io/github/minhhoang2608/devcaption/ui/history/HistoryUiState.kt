package io.github.minhhoang2608.devcaption.ui.history

import io.github.minhhoang2608.devcaption.domain.HistoryItem

data class HistoryUiState(
  val query: String = "",
  val favoritesOnly: Boolean = false,
  val items: List<HistoryItem> = emptyList(),
  /** When [items] were read; decides what "Hôm nay" is. */
  val nowMillis: Long = 0,
  /** The last deleted item while it can still be restored. */
  val deleted: HistoryItem? = null,
  /** Nothing is stored at all. False while loading, searching or filtering. */
  val nothingSaved: Boolean = false,
)
