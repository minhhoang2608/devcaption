package io.github.minhhoang2608.devcaption.data.db

import androidx.room.Entity
import androidx.room.Fts4

/** FTS4 index over the folded columns of [HistoryEntity] (external content, kept by triggers). */
@Fts4(contentEntity = HistoryEntity::class)
@Entity(tableName = "history_fts")
data class HistoryFtsEntity(val sourceFolded: String, val resultFolded: String)
