package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.SessionRepository

/**
 * Writes [data] through the normal repository API so ids come out 1..n in fixture order. Used to
 * seed the on-disk E2E database.
 */
suspend fun SessionRepository.seed(data: FakeSessionRepository.Data) {
  for (s in data.sessions) {
    val id = startSession(s.startedAtMillis)
    for (seg in data.segments.filter { it.sessionId == s.id }) {
      val segId = appendSegment(id, seg)
      val vi = seg.textVi
      if (vi != null) updateSegmentTranslation(segId, vi, seg.engine ?: CaptionSource.Online)
    }
    finishSession(id, s.durationSec)
    renameSession(id, s.title)
  }
}
