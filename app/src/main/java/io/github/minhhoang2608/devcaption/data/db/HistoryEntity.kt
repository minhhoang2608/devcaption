package io.github.minhhoang2608.devcaption.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One saved translation. [sourceFolded] and [resultFolded] hold `String.fold()` of the texts so
 * FTS4 can search without diacritics. [direction] is `Direction.name`, [createdAt] epoch ms UTC.
 */
@Entity(tableName = "history", indices = [Index(value = ["createdAt"])])
data class HistoryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val source: String,
  val result: String,
  val sourceFolded: String,
  val resultFolded: String,
  val direction: String,
  val engine: String,
  @ColumnInfo(defaultValue = "0") val favorite: Boolean = false,
  val createdAt: Long,
)
