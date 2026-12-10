package io.github.minhhoang2608.devcaption.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One glossary term. The unique index on [term] uses NOCASE collation, so "Deploy" and "deploy"
 * collide (SQLite folds ASCII letters only, which fits English IT terms).
 */
@Entity(tableName = "glossary", indices = [Index(value = ["term"], unique = true)])
data class GlossaryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  @ColumnInfo(collate = ColumnInfo.NOCASE) val term: String,
  /** Diacritics-free lower-case form used for search; filled by the glossary feature. */
  val termFolded: String,
  val translation: String? = null,
  /** Diacritics-free lower-case [translation] for search; "" when there is none. */
  @ColumnInfo(defaultValue = "") val translationFolded: String = "",
  @ColumnInfo(defaultValue = "0") val keepEnglish: Boolean = false,
  val note: String? = null,
)
