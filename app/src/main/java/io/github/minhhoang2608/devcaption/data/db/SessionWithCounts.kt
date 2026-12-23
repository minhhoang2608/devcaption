package io.github.minhhoang2608.devcaption.data.db

import androidx.room.Embedded

/** A session row plus the distinct speaker count derived from its segments at query time. */
data class SessionWithCounts(@Embedded val session: SessionEntity, val speakerCount: Int)
