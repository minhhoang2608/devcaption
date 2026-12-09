package io.github.minhhoang2608.devcaption.domain

/**
 * One saved translation.
 *
 * [engine] is a `TranslationSource.label`, [createdAt] is epoch milliseconds UTC, and `id = 0`
 * means "not stored yet".
 */
data class HistoryItem(
  val id: Long = 0,
  val source: String,
  val result: String,
  val direction: Direction,
  val engine: String,
  val favorite: Boolean = false,
  val createdAt: Long,
)
