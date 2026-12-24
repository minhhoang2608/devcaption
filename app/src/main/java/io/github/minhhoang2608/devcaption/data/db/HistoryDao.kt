package io.github.minhhoang2608.devcaption.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
  @Insert suspend fun insert(entity: HistoryEntity): Long

  /** Keeps [HistoryEntity.id]; replaces a row with the same id. */
  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertWithId(entity: HistoryEntity)

  @Query("UPDATE history SET favorite = :favorite WHERE id = :id")
  suspend fun setFavorite(id: Long, favorite: Boolean): Int

  @Query("DELETE FROM history WHERE id = :id") suspend fun delete(id: Long)

  @Query(
    "SELECT * FROM history WHERE (:favoritesOnly = 0 OR favorite = 1) " +
      "ORDER BY createdAt DESC, id DESC"
  )
  fun observeAll(favoritesOnly: Boolean): Flow<List<HistoryEntity>>

  /** [pattern] is a LIKE pattern with `\` as the escape character. */
  @Query(
    "SELECT * FROM history WHERE (sourceFolded LIKE :pattern ESCAPE '\\' " +
      "OR resultFolded LIKE :pattern ESCAPE '\\') AND (:favoritesOnly = 0 OR favorite = 1) " +
      "ORDER BY createdAt DESC, id DESC"
  )
  fun observeLike(pattern: String, favoritesOnly: Boolean): Flow<List<HistoryEntity>>
}
