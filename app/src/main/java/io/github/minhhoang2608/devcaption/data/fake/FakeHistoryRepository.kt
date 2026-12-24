package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.domain.HistoryRepository
import io.github.minhhoang2608.devcaption.domain.fold
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory [HistoryRepository]. */
class FakeHistoryRepository(initial: List<HistoryItem> = emptyList()) : HistoryRepository {
  private val items = MutableStateFlow(initial)
  private var nextId = (initial.maxOfOrNull { it.id } ?: 0L) + 1

  override suspend fun add(item: HistoryItem): Long {
    val id = nextId++
    items.value = items.value + item.copy(id = id)
    return id
  }

  override suspend fun restore(item: HistoryItem) {
    items.value = items.value.filterNot { it.id == item.id } + item
    if (item.id >= nextId) nextId = item.id + 1
  }

  override fun observe(query: String, favoritesOnly: Boolean): Flow<List<HistoryItem>> {
    val q = query.fold()
    return items.map { list ->
      list
        .filter { !favoritesOnly || it.favorite }
        .filter { q.isBlank() || it.source.fold().contains(q) || it.result.fold().contains(q) }
        .sortedWith(compareByDescending<HistoryItem> { it.createdAt }.thenByDescending { it.id })
    }
  }

  override suspend fun setFavorite(id: Long, favorite: Boolean): Boolean {
    val exists = items.value.any { it.id == id }
    if (exists) {
      items.value = items.value.map { if (it.id == id) it.copy(favorite = favorite) else it }
    }
    return exists
  }

  override suspend fun delete(id: Long) {
    items.value = items.value.filterNot { it.id == id }
  }
}
