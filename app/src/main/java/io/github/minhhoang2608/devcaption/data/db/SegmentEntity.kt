package io.github.minhhoang2608.devcaption.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One speaker turn. [engine] is `CaptionSource.name` or null while the translation is pending; the
 * folded columns hold `String.fold()` of the texts (`""` when [textVi] is null).
 */
@Entity(
  tableName = "segment",
  foreignKeys =
    [
      ForeignKey(
        entity = SessionEntity::class,
        parentColumns = ["id"],
        childColumns = ["sessionId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index(value = ["sessionId"])],
)
data class SegmentEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val sessionId: Long,
  val speaker: Int,
  val startMs: Long,
  val textEn: String,
  val textVi: String?,
  val engine: String?,
  val textEnFolded: String,
  val textViFolded: String,
)
