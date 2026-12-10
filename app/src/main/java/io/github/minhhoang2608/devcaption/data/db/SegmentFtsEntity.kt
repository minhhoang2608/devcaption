package io.github.minhhoang2608.devcaption.data.db

import androidx.room.Entity
import androidx.room.Fts4

/** FTS4 index over the folded columns of [SegmentEntity] (external content, kept by triggers). */
@Fts4(contentEntity = SegmentEntity::class)
@Entity(tableName = "segment_fts")
data class SegmentFtsEntity(val textEnFolded: String, val textViFolded: String)
