package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.flow.Flow

/** Storage of the user's glossary. */
interface GlossaryRepository {
  /**
   * Entries whose term or translation contains [query], compared with [fold] (case and diacritic
   * insensitive). A blank query returns everything. Sorted by folded term. Emits again on change.
   */
  fun observe(query: String): Flow<List<GlossaryEntry>>

  /** Inserts [entry] with a fresh id and returns that id. */
  suspend fun add(entry: GlossaryEntry): Long

  /** Replaces the entry with the same id. */
  suspend fun update(entry: GlossaryEntry)

  /** Removes the entry with the same id. */
  suspend fun delete(entry: GlossaryEntry)

  /**
   * Re-inserts [entry] keeping its id (undo of [delete]), only if no other entry has the same term
   * (trimmed and folded). Otherwise changes nothing and returns false.
   */
  suspend fun restore(entry: GlossaryEntry): Boolean

  /**
   * Updates the entry whose trimmed, folded term equals that of [entry] (keeping its id), or
   * inserts a new one. Returns the id used.
   */
  suspend fun upsertByTerm(entry: GlossaryEntry): Long

  suspend fun all(): List<GlossaryEntry>
}
