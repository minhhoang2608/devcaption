package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.flow.Flow

/** Storage of translation history. */
interface HistoryRepository {
  /** Stores [item] with a fresh id (any id on [item] is ignored) and returns that id. */
  suspend fun add(item: HistoryItem): Long

  /**
   * Items whose source or result contains [query], compared with [fold] (case and diacritic
   * insensitive; a blank query matches everything). With [favoritesOnly] only favourites are
   * listed. Sorted by createdAt descending, ties by id descending. Emits again on every change.
   *
   * Note for the Room implementation: FTS4 does not fold diacritics, so store folded columns or
   * post-filter to match this contract.
   */
  fun observe(query: String, favoritesOnly: Boolean): Flow<List<HistoryItem>>

  /** Does nothing for an unknown [id]. */
  suspend fun setFavorite(id: Long, favorite: Boolean)

  /** Does nothing for an unknown [id]. */
  suspend fun delete(id: Long)
}
