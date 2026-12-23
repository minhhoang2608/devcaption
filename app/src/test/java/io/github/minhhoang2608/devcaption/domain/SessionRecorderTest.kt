package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val BASE = 1_700_000_000_000L

@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.virtualClock(): Clock =
  object : Clock() {
    override fun getZone() = ZoneOffset.UTC

    override fun withZone(zone: java.time.ZoneId?) = this

    override fun instant(): Instant = Instant.ofEpochMilli(BASE + testScheduler.currentTime)
  }

private fun cap(
  id: Long,
  en: String,
  vi: String? = null,
  source: CaptionSource? = null,
  interim: Boolean = false,
  speaker: Int = 0,
) = Caption(id, speaker, en, vi, source, interim)

@OptIn(ExperimentalCoroutinesApi::class)
class SessionRecorderTest {
  private fun TestScope.recorder(repo: FakeSessionRepository) =
    SessionRecorder(repo, virtualClock()) { "Phiên $it" }

  @Test
  fun `records finals with translation and duration`() = runTest {
    val repo = FakeSessionRepository.empty()
    val rec = recorder(repo)
    val captions = MutableStateFlow<List<Caption>>(emptyList())
    rec.start()
    val job = launch { rec.observe(captions) }
    runCurrent()
    advanceTimeBy(5_000)
    captions.value = listOf(cap(1, "hello", speaker = 1))
    runCurrent()
    advanceTimeBy(1_500_000)
    captions.value = listOf(cap(1, "hello", "xin chào", CaptionSource.Online, speaker = 1))
    runCurrent()
    job.cancel()
    rec.stop()

    val sessions = repo.sessions("").first()
    assertEquals(1, sessions.size)
    val detail = repo.session(sessions[0].id).first()!!
    assertEquals(1505, detail.summary.durationSec)
    assertEquals(BASE, detail.summary.startedAtMillis)
    assertTrue(detail.summary.title.isNotBlank())
    val seg = detail.segments.single()
    assertEquals(5_000L, seg.startMs)
    assertEquals(1, seg.speakerIndex)
    assertEquals("hello", seg.textEn)
    assertEquals("xin chào", seg.textVi)
    assertEquals(CaptionSource.Online, seg.engine)
    assertEquals(1, detail.summary.llmCalls)
  }

  @Test
  fun `final of the Toi speaker is stored`() = runTest {
    val repo = FakeSessionRepository.empty()
    val rec = recorder(repo)
    val captions = MutableStateFlow<List<Caption>>(emptyList())
    rec.start()
    val job = launch { rec.observe(captions) }
    runCurrent()
    captions.value = listOf(cap(1, "my own words", speaker = 1))
    runCurrent()
    job.cancel()
    rec.stop()
    val id = repo.sessions("").first().single().id
    val seg = repo.session(id).first()!!.segments.single()
    assertEquals(1, seg.speakerIndex)
    assertEquals("my own words", seg.textEn)
  }

  @Test
  fun `segment exists with pending translation then gets offline text`() = runTest {
    val repo = FakeSessionRepository.empty()
    val rec = recorder(repo)
    val captions = MutableStateFlow(listOf(cap(1, "hi")))
    rec.start()
    val job = launch { rec.observe(captions) }
    runCurrent()
    val id = repo.sessions("").first().single().id
    val pending = repo.session(id).first()!!.segments.single()
    assertNull(pending.textVi)
    assertNull(pending.engine)
    captions.value = listOf(cap(1, "hi", "chào", CaptionSource.Offline))
    runCurrent()
    val done = repo.session(id).first()!!.segments.single()
    assertEquals("chào", done.textVi)
    assertEquals(CaptionSource.Offline, done.engine)
    assertEquals(1, repo.session(id).first()!!.segments.size)
    job.cancel()
  }

  @Test
  fun `a card that grows after a pause updates its segment`() = runTest {
    val repo = FakeSessionRepository.empty()
    val rec = recorder(repo)
    val captions = MutableStateFlow(listOf(cap(1, "We deploy")))
    rec.start()
    val job = launch { rec.observe(captions) }
    runCurrent()
    captions.value =
      listOf(cap(1, "We deploy to staging.", "Triển khai lên staging.", CaptionSource.Online))
    runCurrent()
    val id = repo.sessions("").first().single().id
    val seg = repo.session(id).first()!!.segments.single()
    assertEquals("We deploy to staging.", seg.textEn)
    assertEquals("Triển khai lên staging.", seg.textVi)
    job.cancel()
  }

  @Test
  fun `interim captions are not stored`() = runTest {
    val repo = FakeSessionRepository.empty()
    val rec = recorder(repo)
    val captions = MutableStateFlow(listOf(cap(1, "he", interim = true)))
    rec.start()
    val job = launch { rec.observe(captions) }
    runCurrent()
    val id = repo.sessions("").first().single().id
    assertTrue(repo.session(id).first()!!.segments.isEmpty())
    captions.value = listOf(cap(1, "hello", interim = true))
    runCurrent()
    assertTrue(repo.session(id).first()!!.segments.isEmpty())
    captions.value = listOf(cap(2, "hello there"))
    runCurrent()
    assertEquals(listOf("hello there"), repo.session(id).first()!!.segments.map { it.textEn })
    job.cancel()
  }

  @Test
  fun `cancelling without stop keeps captured segments`() = runTest {
    val repo = FakeSessionRepository.empty()
    val rec = recorder(repo)
    val captions = MutableStateFlow(listOf(cap(1, "a"), cap(2, "b")))
    rec.start()
    val job = launch { rec.observe(captions) }
    runCurrent()
    job.cancel()
    val id = repo.sessions("").first().single().id
    val detail = repo.session(id).first()!!
    assertEquals(2, detail.segments.size)
    assertEquals(0, detail.summary.durationSec)
  }

  @Test
  fun `second session does not touch the first`() = runTest {
    val repo = FakeSessionRepository.empty()
    val rec = recorder(repo)
    val captions = MutableStateFlow(listOf(cap(1, "one", "một", CaptionSource.Online)))
    rec.start()
    var job = launch { rec.observe(captions) }
    runCurrent()
    advanceTimeBy(10_000)
    job.cancel()
    rec.stop()
    val firstId = repo.sessions("").first().single().id
    val snapshot = repo.session(firstId).first()

    advanceTimeBy(1_000)
    captions.value = listOf(cap(1, "two"))
    rec.start()
    job = launch { rec.observe(captions) }
    runCurrent()
    job.cancel()
    rec.stop()

    val ids = repo.sessions("").first().map { it.id }
    assertEquals(2, ids.distinct().size)
    assertEquals(snapshot, repo.session(firstId).first())
    val second = repo.session(ids.first { it != firstId }).first()!!
    assertEquals(listOf("two"), second.segments.map { it.textEn })
  }

  @Test
  fun `writes speaker renames through to the repository`() = runTest {
    val repo = FakeSessionRepository.empty()
    val speakers = MutableStateFlow<Map<Int, SpeakerInfo>>(emptyMap())
    val rec = SessionRecorder(repo, virtualClock(), speakers) { "Phiên $it" }
    rec.start()
    val job = launch { rec.observe(MutableStateFlow(emptyList())) }
    runCurrent()
    val id = repo.sessions("").first().single().id
    speakers.value = mapOf(0 to SpeakerInfo("Sarah"), 1 to SpeakerInfo(isMe = true))
    runCurrent()
    assertEquals(
      mapOf(0 to SpeakerInfo("Sarah"), 1 to SpeakerInfo(isMe = true)),
      repo.speakers(id).first(),
    )
    speakers.value = mapOf(0 to SpeakerInfo(""), 1 to SpeakerInfo(isMe = true))
    runCurrent()
    assertNull(repo.speakers(id).first()[0]?.name)
    job.cancel()
  }

  @Test
  fun `toggling isMe on an existing speaker is stored`() = runTest {
    val repo = FakeSessionRepository.empty()
    val speakers = MutableStateFlow(mapOf(0 to SpeakerInfo("Sarah")))
    val rec = SessionRecorder(repo, virtualClock(), speakers) { "Phiên $it" }
    rec.start()
    val job = launch { rec.observe(MutableStateFlow(emptyList())) }
    runCurrent()
    val id = repo.sessions("").first().single().id
    assertEquals(mapOf(0 to SpeakerInfo("Sarah")), repo.speakers(id).first())
    speakers.value = mapOf(0 to SpeakerInfo("Sarah", isMe = true))
    runCurrent()
    assertEquals(mapOf(0 to SpeakerInfo("Sarah", true)), repo.speakers(id).first())
    job.cancel()
  }

  @Test
  fun `a speaker that drops out of the map is saved as default`() = runTest {
    val repo = FakeSessionRepository.empty()
    val speakers =
      MutableStateFlow(mapOf(0 to SpeakerInfo("Sarah"), 1 to SpeakerInfo("Bob", isMe = true)))
    val rec = SessionRecorder(repo, virtualClock(), speakers) { "Phiên $it" }
    rec.start()
    val job = launch { rec.observe(MutableStateFlow(emptyList())) }
    runCurrent()
    val id = repo.sessions("").first().single().id
    speakers.value = mapOf(0 to SpeakerInfo("Sarah"))
    runCurrent()
    val stored = repo.speakers(id).first()
    assertEquals(SpeakerInfo("Sarah"), stored[0])
    assertEquals(SpeakerInfo(), stored[1])
    job.cancel()
  }

  @Test
  fun `a second start does not carry over saved speaker state`() = runTest {
    val repo = FakeSessionRepository.empty()
    val speakers = MutableStateFlow(mapOf(0 to SpeakerInfo("Sarah")))
    val rec = SessionRecorder(repo, virtualClock(), speakers) { "Phiên $it" }
    rec.start()
    var job = launch { rec.observe(MutableStateFlow(emptyList())) }
    runCurrent()
    job.cancel()
    rec.stop()
    val first = repo.sessions("").first().single().id

    rec.start()
    job = launch { rec.observe(MutableStateFlow(emptyList())) }
    runCurrent()
    val second = repo.sessions("").first().map { it.id }.single { it != first }
    assertEquals(mapOf(0 to SpeakerInfo("Sarah")), repo.speakers(second).first())
    job.cancel()
  }

  @Test
  fun `continueSession keeps title and duration and preloads speakers`() = runTest {
    val repo = FakeSessionRepository.empty()
    val id = repo.startSession(1_000)
    repo.renameSession(id, "Họp sáng")
    repo.finishSession(id, 60)
    repo.saveSpeaker(id, 0, SpeakerInfo("Sarah"))
    val speakers = MutableStateFlow<Map<Int, SpeakerInfo>>(emptyMap())
    val rec = SessionRecorder(repo, virtualClock(), speakers) { "Phiên $it" }
    val stored = repo.speakers(id).first()
    rec.continueSession(id, 60, stored)
    val captions = MutableStateFlow<List<Caption>>(emptyList())
    val job = launch { rec.observe(captions) }
    runCurrent()
    // The directory is still loading: the stored speaker must survive.
    assertEquals(mapOf(0 to SpeakerInfo("Sarah")), repo.speakers(id).first())
    advanceTimeBy(5_000)
    captions.value = listOf(cap(1, "again"))
    runCurrent()
    advanceTimeBy(5_000)
    rec.stop()
    job.cancel()

    val session = repo.sessions("").first().single()
    assertEquals("Họp sáng", session.title)
    assertEquals(70, session.durationSec)
    val segments = repo.session(id).first()!!.segments
    assertEquals(listOf("again"), segments.map { it.textEn })
    assertEquals(65_000L, segments.single().startMs)
  }
}
