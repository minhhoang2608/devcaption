package io.github.minhhoang2608.devcaption.data.db

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.domain.HistoryRepository
import io.github.minhhoang2608.devcaption.domain.fold
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Room-backed history. Search folds the query, narrows candidates with a LIKE scan over the folded
 * columns and post-filters with `contains` so the result equals
 * [io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository]. FTS4 is not used because
 * its tokenizer glues words to Unicode punctuation such as “ ” … — and no-break spaces.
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
    return dao.observeLike("%${escapeLike(q)}%", favoritesOnly).map { list ->
      list.filter { it.sourceFolded.contains(q) || it.resultFolded.contains(q) }.map { it.toItem() }
    }
  }

  override suspend fun setFavorite(id: Long, favorite: Boolean): Boolean =
    dao.setFavorite(id, favorite) > 0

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
}
