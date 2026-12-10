package io.github.minhhoang2608.devcaption.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Usage counters for one UTC day. [date] is `yyyy-MM-dd`. */
@Entity(tableName = "usage_day")
data class UsageDayEntity(
  @PrimaryKey val date: String,
  @ColumnInfo(defaultValue = "0") val openRouterCalls: Int = 0,
  @ColumnInfo(defaultValue = "0") val deepgramSeconds: Long = 0,
  @ColumnInfo(defaultValue = "0") val sonioxSeconds: Long = 0,
  @ColumnInfo(defaultValue = "0") val offlineCalls: Int = 0,
)
