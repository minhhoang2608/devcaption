package io.github.minhhoang2608.devcaption.domain

/** One finished live translation: English [en] and its Vietnamese [vi]. */
data class ContextPair(val en: String, val vi: String)

/**
 * The last successful (en, vi) pairs of a live session, used as prompt context. Only finished
 * translations must be added (the caller's contract). Keeps at most [MAX] pairs, so memory stays
 * constant. Not thread-safe: use it from a single coroutine.
 */
class LiveContext {
  private val pairs = ArrayDeque<ContextPair>()

  fun add(en: String, vi: String) {
    pairs.addLast(ContextPair(en, vi))
    while (pairs.size > MAX) pairs.removeFirst()
  }

  /** Up to the last three pairs, oldest first. */
  fun recent(): List<ContextPair> = pairs.toList()

  fun clear() = pairs.clear()

  private companion object {
    const val MAX = 3
  }
}
