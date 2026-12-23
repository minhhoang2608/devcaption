package io.github.minhhoang2608.devcaption.data.db

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.domain.HistoryRepository
import io.github.minhhoang2608.devcaption.domain.fold
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Room-backed history. Search folds the query, narrows candidates with FTS4 word-prefix matching
 * (every token must start a word) and post-filters with `contains` so the result equals
 * [io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository]. When a token is shorter
 * than 2 characters or the query has no usable token, a LIKE scan over the folded columns is used
 * instead. Mid-word substrings of longer tokens (e.g. "ploy" in "deploy") are only found through
 * the LIKE path, so FTS results are a subset of the Fake's for such queries.
 */
class RoomHistoryRepository(private val dao: HistoryDao) : HistoryRepository {
  override suspend fun add(item: HistoryItem): Long = dao.insert(item.toEntity(id = 0))

  override suspend fun restore(item: HistoryItem) = dao.insertWithId(item.toEntity(id = item.id))

  private fun HistoryItem.toEntity(id: Long) =
    HistoryEntity(
      id = id,
      source = source,
      result = result,
      sourceFolded = source.fold(),
      resultFolded = result.fold(),
      direction = direction.name,
      engine = engine,
      favorite = favorite,
      createdAt = createdAt,
    )

  override fun observe(query: String, favoritesOnly: Boolean): Flow<List<HistoryItem>> {
    val q = query.fold()
    if (q.isBlank()) return dao.observeAll(favoritesOnly).map { rows -> rows.map { it.toItem() } }
    val tokens = q.split(NON_TOKEN).filter { it.isNotEmpty() }
    val rows =
      if (tokens.isEmpty() || tokens.any { it.length < 2 }) {
        dao.observeLike("%${escapeLike(q)}%", favoritesOnly)
      } else {
        dao.observeMatch(tokens.joinToString(" ") { "$it*" }, favoritesOnly)
      }
    return rows.map { list ->
      list.filter { it.sourceFolded.contains(q) || it.resultFolded.contains(q) }.map { it.toItem() }
    }
  }

  override suspend fun setFavorite(id: Long, favorite: Boolean) = dao.setFavorite(id, favorite)

  override suspend fun delete(id: Long) = dao.delete(id)

  private fun escapeLike(s: String) =
    s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

  private fun HistoryEntity.toItem() =
    HistoryItem(
      id = id,
      source = source,
      result = result,
      direction = Direction.valueOf(direction),
      engine = engine,
      favorite = favorite,
      createdAt = createdAt,
    )

  private companion object {
    val NON_TOKEN = Regex("[^a-z0-9]+")
  }
}
