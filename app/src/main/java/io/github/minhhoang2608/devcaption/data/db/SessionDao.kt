package io.github.minhhoang2608.devcaption.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
abstract class SessionDao {
  @Insert abstract suspend fun insertSession(entity: SessionEntity): Long

  @Insert abstract suspend fun insertSegmentRow(entity: SegmentEntity): Long

  @Query(
    "SELECT s.*, $SPEAKER_COUNT FROM session s WHERE s.pendingDeleteAt IS NULL ORDER BY s.startedAt DESC, s.id DESC"
  )
  abstract fun observeAllSessions(): Flow<List<SessionWithCounts>>

  /** [pattern] is a LIKE pattern with `\` as the escape character. */
  @Query(
    "SELECT * FROM segment WHERE (textEnFolded LIKE :pattern ESCAPE '\\' " +
      "OR textViFolded LIKE :pattern ESCAPE '\\') AND sessionId IN " +
      "(SELECT id FROM session WHERE pendingDeleteAt IS NULL)"
  )
  abstract fun observeCandidatesLike(pattern: String): Flow<List<SegmentEntity>>

  @Query("SELECT s.*, $SPEAKER_COUNT FROM session s WHERE s.id = :id AND s.pendingDeleteAt IS NULL")
  abstract fun observeSession(id: Long): Flow<SessionWithCounts?>

  @Query(
    "SELECT summaryText, summaryStatus, summaryError, summaryUpdatedAt FROM session WHERE id = :id"
  )
  abstract fun observeSummaryRow(id: Long): Flow<SummaryRow?>

  /** Does nothing for an unknown session. */
  @Query(
    "UPDATE session SET summaryText = :text, summaryStatus = :status, summaryError = :error, " +
      "summaryUpdatedAt = :updatedAt WHERE id = :id"
  )
  abstract suspend fun updateSummary(
    id: Long,
    text: String?,
    status: String,
    error: String?,
    updatedAt: Long,
  )

  @Query("SELECT summaryText FROM session WHERE id = :id")
  abstract suspend fun summaryTextOf(id: Long): String?

  @Query(
    "SELECT * FROM segment WHERE sessionId = :id AND sessionId IN " +
      "(SELECT id FROM session WHERE pendingDeleteAt IS NULL) ORDER BY startMs, id"
  )
  abstract fun observeSegments(id: Long): Flow<List<SegmentEntity>>

  @Query(
    "SELECT * FROM segment WHERE sessionId = :id AND sessionId IN " +
      "(SELECT id FROM session WHERE pendingDeleteAt IS NULL) AND " +
      "(textEnFolded LIKE :pattern ESCAPE '\\' OR textViFolded LIKE :pattern ESCAPE '\\') " +
      "ORDER BY startMs, id"
  )
  abstract fun observeSegmentsLike(id: Long, pattern: String): Flow<List<SegmentEntity>>

  @Query(
    "UPDATE segment SET textVi = :textVi, textViFolded = :textViFolded, engine = :engine " +
      "WHERE id = :segmentId"
  )
  abstract suspend fun updateTranslationRow(
    segmentId: Long,
    textVi: String,
    textViFolded: String,
    engine: String,
  )

  @Query("UPDATE segment SET textEn = :textEn, textEnFolded = :textEnFolded WHERE id = :segmentId")
  abstract suspend fun updateEnglish(segmentId: Long, textEn: String, textEnFolded: String)

  @Query("SELECT sessionId FROM segment WHERE id = :segmentId")
  abstract suspend fun sessionIdOfSegment(segmentId: Long): Long?

  @Query(
    "UPDATE session SET " +
      "llmCalls = (SELECT COUNT(*) FROM segment WHERE sessionId = :id AND engine = 'Online'), " +
      "offlineCalls = (SELECT COUNT(*) FROM segment WHERE sessionId = :id AND engine = 'Offline') " +
      "WHERE id = :id"
  )
  abstract suspend fun recomputeCalls(id: Long)

  @Query("UPDATE session SET durationSec = :durationSec WHERE id = :id")
  abstract suspend fun setDuration(id: Long, durationSec: Int)

  @Query("UPDATE session SET title = :title, titleFolded = :titleFolded WHERE id = :id")
  abstract suspend fun setTitle(id: Long, title: String, titleFolded: String)

  @Query("SELECT * FROM speaker WHERE sessionId = :id ORDER BY `index`")
  abstract fun observeSpeakers(id: Long): Flow<List<SpeakerEntity>>

  @Query("DELETE FROM speaker WHERE sessionId = :id") abstract suspend fun deleteSpeakers(id: Long)

  @Upsert abstract suspend fun upsertSpeakerRow(entity: SpeakerEntity)

  /** Does nothing for an unknown session (the foreign key would fail). */
  @Transaction
  open suspend fun saveSpeaker(entity: SpeakerEntity) {
    if (sessionExists(entity.sessionId)) upsertSpeakerRow(entity)
  }

  /** Hides ([at] set) or shows ([at] null) a session. Does nothing for an unknown id. */
  @Query("UPDATE session SET pendingDeleteAt = :at WHERE id = :id")
  abstract suspend fun setPendingDelete(id: Long, at: Long?)

  @Query("SELECT id FROM session WHERE pendingDeleteAt IS NOT NULL ORDER BY id")
  abstract suspend fun pendingDeleteIds(): List<Long>

  @Query("DELETE FROM segment WHERE sessionId = :id") abstract suspend fun deleteSegments(id: Long)

  @Query("DELETE FROM session WHERE id = :id") abstract suspend fun deleteSessionRow(id: Long)

  @Transaction
  open suspend fun appendSegment(entity: SegmentEntity): Long {
    val exists = sessionExists(entity.sessionId)
    if (!exists) return -1
    val id = insertSegmentRow(entity)
    recomputeCalls(entity.sessionId)
    return id
  }

  @Query("SELECT COUNT(*) > 0 FROM session WHERE id = :id")
  abstract suspend fun sessionExists(id: Long): Boolean

  @Transaction
  open suspend fun updateTranslation(
    segmentId: Long,
    textVi: String,
    textViFolded: String,
    engine: String,
  ) {
    val sessionId = sessionIdOfSegment(segmentId) ?: return
    updateTranslationRow(segmentId, textVi, textViFolded, engine)
    recomputeCalls(sessionId)
  }

  @Transaction
  open suspend fun deleteSession(id: Long) {
    deleteSegments(id)
    deleteSpeakers(id)
    deleteSessionRow(id)
  }
}

/** Summary columns of one session row. */
data class SummaryRow(
  val summaryText: String?,
  val summaryStatus: String,
  val summaryError: String?,
  val summaryUpdatedAt: Long?,
)

private const val SPEAKER_COUNT =
  "(SELECT COUNT(DISTINCT speaker) FROM segment WHERE sessionId = s.id) AS speakerCount"
