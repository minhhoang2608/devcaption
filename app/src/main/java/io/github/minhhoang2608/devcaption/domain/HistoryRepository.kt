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

  /**
   * Returns true when a row with [id] exists and was updated, false for an unknown or deleted [id]
   * (nothing changes then).
   */
  suspend fun setFavorite(id: Long, favorite: Boolean): Boolean

  /**
   * Puts back a deleted [item] (undo): keeps its id, createdAt, favorite and every other field. An
   * existing row with the same id is replaced. Search finds it again.
   */
  suspend fun restore(item: HistoryItem)

  /** Does nothing for an unknown [id]. */
  suspend fun delete(id: Long)
}
