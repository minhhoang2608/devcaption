package io.github.minhhoang2608.devcaption.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One live-caption session. [titleFolded] is `String.fold()` of [title]. [llmCalls] and
 * [offlineCalls] are derived from the segment engines by [SessionDao]. [startedAt] is epoch ms UTC.
 */
@Entity(tableName = "session", indices = [Index(value = ["startedAt"])])
data class SessionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val titleFolded: String,
  val startedAt: Long,
  @ColumnInfo(defaultValue = "0") val durationSec: Int = 0,
  @ColumnInfo(defaultValue = "0") val llmCalls: Int = 0,
  @ColumnInfo(defaultValue = "0") val offlineCalls: Int = 0,
  val summaryText: String? = null,
  @ColumnInfo(defaultValue = "NONE") val summaryStatus: String = "NONE",
  val summaryError: String? = null,
  val summaryUpdatedAt: Long? = null,
  /** Epoch ms UTC when the user deleted the session and it awaits the commit; null = visible. */
  val pendingDeleteAt: Long? = null,
)
