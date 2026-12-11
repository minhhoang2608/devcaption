package io.github.minhhoang2608.devcaption.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * Name and "Tôi" flag of one speaker of a session. [color] is the palette slot (`index % 6`). A
 * null [name] means the default "Người N" label.
 */
@Entity(
  tableName = "speaker",
  primaryKeys = ["sessionId", "index"],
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
data class SpeakerEntity(
  val sessionId: Long,
  val index: Int,
  val name: String?,
  val color: Int,
  @ColumnInfo(defaultValue = "0") val isMe: Boolean = false,
)
