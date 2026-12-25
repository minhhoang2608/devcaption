package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.SessionDetail
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import io.github.minhhoang2608.devcaption.domain.SessionSummaryState
import io.github.minhhoang2608.devcaption.domain.SpeakerInfo
import io.github.minhhoang2608.devcaption.domain.SummaryFailure
import io.github.minhhoang2608.devcaption.domain.SummaryStatus
import io.github.minhhoang2608.devcaption.domain.TranscriptSegment
import io.github.minhhoang2608.devcaption.domain.fold
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** In-memory [SessionRepository]. Call counts are derived from segment engines. */
class FakeSessionRepository(
  initial: Data = FIXTURE,
  private val clock: () -> Long = System::currentTimeMillis,
) : SessionRepository {
  /** Stored session without derived counts. */
  data class Stored(
    val id: Long,
    val title: String,
    val startedAtMillis: Long,
    val durationSec: Int,
    val summary: SessionSummaryState = SessionSummaryState.NONE,
    val pendingDelete: Boolean = false,
  )

  data class Data(val sessions: List<Stored>, val segments: List<TranscriptSegment>)

  private val state = MutableStateFlow(initial)
  private val speakerState = MutableStateFlow<Map<Long, Map<Int, SpeakerInfo>>>(emptyMap())
  private var nextSessionId = (initial.sessions.maxOfOrNull { it.id } ?: 0L) + 1
  private var nextSegmentId = (initial.segments.maxOfOrNull { it.id } ?: 0L) + 1

  private fun Data.summary(s: Stored): SessionSummary {
    val own = segments.filter { it.sessionId == s.id }
    return SessionSummary(
      id = s.id,
      title = s.title,
      startedAtMillis = s.startedAtMillis,
      durationSec = s.durationSec,
      llmCalls = own.count { it.engine == CaptionSource.Online },
      offlineCalls = own.count { it.engine == CaptionSource.Offline },
      speakerCount = own.map { it.speakerIndex }.distinct().size,
    )
  }

  private fun TranscriptSegment.matches(q: String) =
    textEn.fold().contains(q) || (textVi?.fold()?.contains(q) ?: false)

  override val latestSession: Flow<SessionSummary?>
    get() = sessions("").map { it.firstOrNull() }.distinctUntilChanged()

  override fun sessions(query: String): Flow<List<SessionSummary>> {
    val q = query.fold()
    return state.map { data ->
      data.sessions
        .filter { s ->
          !s.pendingDelete &&
            (q.isBlank() ||
              s.title.fold().contains(q) ||
              data.segments.any { it.sessionId == s.id && it.matches(q) })
        }
        .sortedWith(compareByDescending<Stored> { it.startedAtMillis }.thenByDescending { it.id })
        .map { data.summary(it) }
    }
  }

  override fun session(id: Long): Flow<SessionDetail?> =
    state.map { data ->
      data.sessions
        .firstOrNull { it.id == id && !it.pendingDelete }
        ?.let { s ->
          SessionDetail(
            data.summary(s),
            data.segments
              .filter { it.sessionId == id }
              .sortedWith(compareBy({ it.startMs }, { it.id })),
          )
        }
    }

  override fun searchSegments(id: Long, query: String): Flow<List<TranscriptSegment>> {
    val q = query.fold()
    return state.map { data ->
      val hidden = data.sessions.any { it.id == id && it.pendingDelete }
      data.segments
        .filter { !hidden && it.sessionId == id && (q.isBlank() || it.matches(q)) }
        .sortedWith(compareBy({ it.startMs }, { it.id }))
    }
  }

  override suspend fun startSession(startedAtMillis: Long): Long {
    val id = nextSessionId++
    state.value =
      state.value.let { it.copy(sessions = it.sessions + Stored(id, "", startedAtMillis, 0)) }
    return id
  }

  override suspend fun appendSegment(sessionId: Long, segment: TranscriptSegment): Long {
    val id = nextSegmentId++
    state.value =
      state.value.let {
        it.copy(segments = it.segments + segment.copy(id = id, sessionId = sessionId))
      }
    return id
  }

  override suspend fun updateSegmentEnglish(segmentId: Long, textEn: String) {
    state.value =
      state.value.let { d ->
        d.copy(
          segments = d.segments.map { if (it.id == segmentId) it.copy(textEn = textEn) else it }
        )
      }
  }

  override suspend fun updateSegmentTranslation(
    segmentId: Long,
    textVi: String,
    engine: CaptionSource,
  ) {
    state.value =
      state.value.let { d ->
        d.copy(
          segments =
            d.segments.map {
              if (it.id == segmentId) it.copy(textVi = textVi, engine = engine) else it
            }
        )
      }
  }

  override suspend fun finishSession(id: Long, durationSec: Int) =
    updateSession(id) { it.copy(durationSec = durationSec) }

  override suspend fun renameSession(id: Long, title: String) =
    updateSession(id) { it.copy(title = title) }

  override fun speakers(sessionId: Long): Flow<Map<Int, SpeakerInfo>> =
    speakerState.map { it[sessionId].orEmpty() }

  override suspend fun saveSpeaker(sessionId: Long, index: Int, info: SpeakerInfo) {
    if (state.value.sessions.none { it.id == sessionId }) return
    val clean = info.copy(name = info.name?.trim()?.takeIf { it.isNotEmpty() })
    speakerState.value =
      speakerState.value.let { all ->
        all + (sessionId to (all[sessionId].orEmpty() + (index to clean)))
      }
  }

  override fun observeSummary(id: Long): Flow<SessionSummaryState?> =
    state.map { d -> d.sessions.firstOrNull { it.id == id }?.summary }.distinctUntilChanged()

  override suspend fun setSummaryPending(id: Long) =
    updateSession(id) {
      it.copy(summary = SessionSummaryState(it.summary.text, SummaryStatus.PENDING, null, clock()))
    }

  override suspend fun saveSummary(id: Long, text: String) =
    updateSession(id) {
      it.copy(summary = SessionSummaryState(text, SummaryStatus.READY, null, clock()))
    }

  override suspend fun saveSummaryFailure(id: Long, reason: SummaryFailure) =
    updateSession(id) {
      it.copy(summary = SessionSummaryState(it.summary.text, SummaryStatus.FAILED, reason, clock()))
    }

  override suspend fun hideSession(id: Long) = updateSession(id) { it.copy(pendingDelete = true) }

  override suspend fun restoreSession(id: Long) =
    updateSession(id) { it.copy(pendingDelete = false) }

  override suspend fun pendingDeletes(): List<Long> =
    state.value.sessions.filter { it.pendingDelete }.map { it.id }.sorted()

  override suspend fun deleteSession(id: Long) {
    speakerState.value = speakerState.value - id
    state.value =
      state.value.let { d ->
        Data(d.sessions.filterNot { it.id == id }, d.segments.filterNot { it.sessionId == id })
      }
  }

  private fun updateSession(id: Long, change: (Stored) -> Stored) {
    state.value =
      state.value.let { d ->
        d.copy(sessions = d.sessions.map { if (it.id == id) change(it) else it })
      }
  }

  companion object {
    /** 2026-12-01 09:00 at +07:00, fixed so tests do not depend on the device time zone. */
    const val FIXTURE_START_MILLIS = 1_796_090_400_000L

    val FIXTURE =
      Data(
        sessions = listOf(Stored(1, "Sprint planning", FIXTURE_START_MILLIS, 1500)),
        segments =
          listOf(
            TranscriptSegment(
              id = 1,
              sessionId = 1,
              speakerIndex = 0,
              startMs = 0,
              textEn = "Let's prepare a rollback plan for the release.",
              textVi = "Hãy chuẩn bị kế hoạch rollback cho bản phát hành.",
              engine = CaptionSource.Online,
            ),
            TranscriptSegment(
              id = 2,
              sessionId = 1,
              speakerIndex = 1,
              startMs = 8_000,
              textEn = "We deploy to staging on Friday.",
              textVi = "Chúng ta triển khai lên staging vào thứ Sáu.",
              engine = CaptionSource.Offline,
            ),
          ),
      )

    fun empty() = FakeSessionRepository(Data(emptyList(), emptyList()))
  }
}
