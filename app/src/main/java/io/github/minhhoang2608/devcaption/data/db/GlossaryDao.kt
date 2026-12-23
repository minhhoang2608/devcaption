package io.github.minhhoang2608.devcaption.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GlossaryDao {
  @Query("SELECT * FROM glossary ORDER BY termFolded, id")
  fun observeAll(): Flow<List<GlossaryEntity>>

  /** [pattern] is a LIKE pattern with `\` as the escape character. */
  @Query(
    "SELECT * FROM glossary WHERE termFolded LIKE :pattern ESCAPE '\\' " +
      "OR translationFolded LIKE :pattern ESCAPE '\\' ORDER BY termFolded, id"
  )
  fun observeSearch(pattern: String): Flow<List<GlossaryEntity>>

  @Insert suspend fun insert(entity: GlossaryEntity): Long

  @Update suspend fun update(entity: GlossaryEntity)

  @Query("DELETE FROM glossary WHERE id = :id") suspend fun deleteById(id: Long)

  /** Insert keeping the id; returns -1 and changes nothing on a unique or id conflict. */
  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertOrIgnore(entity: GlossaryEntity): Long

  @Query("SELECT * FROM glossary WHERE termFolded = :folded LIMIT 1")
  suspend fun findByTermFolded(folded: String): GlossaryEntity?

  @Query("SELECT * FROM glossary ORDER BY termFolded, id") suspend fun all(): List<GlossaryEntity>
}
