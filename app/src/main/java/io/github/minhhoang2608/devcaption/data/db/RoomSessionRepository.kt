package io.github.minhhoang2608.devcaption.data.db

import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.SessionDetail
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import io.github.minhhoang2608.devcaption.domain.SpeakerInfo
import io.github.minhhoang2608.devcaption.domain.SpeakerLabels
import io.github.minhhoang2608.devcaption.domain.TranscriptSegment
import io.github.minhhoang2608.devcaption.domain.fold
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Room-backed sessions. Search folds the query, narrows segment candidates with FTS4 word-prefix
 * matching (every token must start a word) and post-filters with `contains` so results equal
 * [io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository]. Tokens shorter than 2
 * characters (or no token) use a LIKE scan instead. Call counts are recomputed from segment engines
 * inside the write transaction.
 */
class RoomSessionRepository(private val dao: SessionDao) : SessionRepository {
  override val latestSession: Flow<SessionSummary?>
    get() = sessions("").map { it.firstOrNull() }.distinctUntilChanged()

  override fun sessions(query: String): Flow<List<SessionSummary>> {
    val q = query.fold()
    if (q.isBlank()) return dao.observeAllSessions().map { rows -> rows.map { it.toSummary() } }
    val ids =
      matchingFlow(q) { dao.observeCandidatesMatch(it) }
        .let { f -> if (f == null) dao.observeCandidatesLike(like(q)) else f }
    return combine(dao.observeAllSessions(), ids) { rows, candidates ->
      val hits =
        candidates
          .filter { it.textEnFolded.contains(q) || it.textViFolded.contains(q) }
          .map { it.sessionId }
          .toSet()
      rows
        .filter { it.session.titleFolded.contains(q) || it.session.id in hits }
        .map { it.toSummary() }
    }
  }

  override fun session(id: Long): Flow<SessionDetail?> =
    combine(dao.observeSession(id), dao.observeSegments(id)) { s, segs ->
      s?.let { SessionDetail(it.toSummary(), segs.map { seg -> seg.toDomain() }) }
    }

  override fun searchSegments(id: Long, query: String): Flow<List<TranscriptSegment>> {
    val q = query.fold()
    val rows =
      if (q.isBlank()) dao.observeSegments(id)
      else
        matchingFlow(q) { dao.observeSegmentsMatch(id, it) } ?: dao.observeSegmentsLike(id, like(q))
    return rows.map { list ->
      list
        .filter { q.isBlank() || it.textEnFolded.contains(q) || it.textViFolded.contains(q) }
        .map { it.toDomain() }
    }
  }

  override suspend fun startSession(startedAtMillis: Long): Long =
    dao.insertSession(SessionEntity(title = "", titleFolded = "", startedAt = startedAtMillis))

  override suspend fun appendSegment(sessionId: Long, segment: TranscriptSegment): Long =
    dao.appendSegment(
      SegmentEntity(
        sessionId = sessionId,
        speaker = segment.speakerIndex,
        startMs = segment.startMs,
        textEn = segment.textEn,
        textVi = segment.textVi,
        engine = segment.engine?.name,
        textEnFolded = segment.textEn.fold(),
        textViFolded = segment.textVi?.fold() ?: "",
      )
    )

  override suspend fun updateSegmentEnglish(segmentId: Long, textEn: String) =
    dao.updateEnglish(segmentId, textEn, textEn.fold())

  override suspend fun updateSegmentTranslation(
    segmentId: Long,
    textVi: String,
    engine: CaptionSource,
  ) = dao.updateTranslation(segmentId, textVi, textVi.fold(), engine.name)

  override suspend fun finishSession(id: Long, durationSec: Int) = dao.setDuration(id, durationSec)

  override suspend fun renameSession(id: Long, title: String) =
    dao.setTitle(id, title, title.fold())

  override fun speakers(sessionId: Long): Flow<Map<Int, SpeakerInfo>> =
    dao.observeSpeakers(sessionId).map { rows ->
      rows.associate { it.index to SpeakerInfo(it.name, it.isMe) }
    }

  override suspend fun saveSpeaker(sessionId: Long, index: Int, info: SpeakerInfo) =
    dao.saveSpeaker(
      SpeakerEntity(
        sessionId = sessionId,
        index = index,
        name = info.name?.trim()?.takeIf { it.isNotEmpty() },
        color = SpeakerLabels.paletteSlot(index),
        isMe = info.isMe,
      )
    )

  override suspend fun deleteSession(id: Long) = dao.deleteSession(id)

  /** Null when the query cannot use FTS4 (a token shorter than 2 characters, or no token). */
  private fun <T> matchingFlow(q: String, build: (String) -> Flow<T>): Flow<T>? {
    val tokens = q.split(NON_TOKEN).filter { it.isNotEmpty() }
    if (tokens.isEmpty() || tokens.any { it.length < 2 }) return null
    return build(tokens.joinToString(" ") { "$it*" })
  }

  private fun like(q: String) =
    "%" + q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"

  private fun SessionWithCounts.toSummary() =
    SessionSummary(
      session.id,
      session.title,
      session.startedAt,
      session.durationSec,
      session.llmCalls,
      session.offlineCalls,
      speakerCount,
    )

  private fun SegmentEntity.toDomain() =
    TranscriptSegment(
      id = id,
      sessionId = sessionId,
      speakerIndex = speaker,
      startMs = startMs,
      textEn = textEn,
      textVi = textVi,
      engine = engine?.let { CaptionSource.valueOf(it) },
    )

  private companion object {
    val NON_TOKEN = Regex("[^a-z0-9]+")
  }
}
