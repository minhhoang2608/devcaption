package io.github.minhhoang2608.devcaption.ui.history

import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionSummarizer
import io.github.minhhoang2608.devcaption.data.fake.FakeSummaryRetry
import io.github.minhhoang2608.devcaption.domain.SessionDetail
import io.github.minhhoang2608.devcaption.domain.SessionSummarizer
import io.github.minhhoang2608.devcaption.domain.SessionSummaryCoordinator
import io.github.minhhoang2608.devcaption.domain.SpeakerInfo
import io.github.minhhoang2608.devcaption.domain.SpeakerLabels
import io.github.minhhoang2608.devcaption.domain.SummarizeResult
import io.github.minhhoang2608.devcaption.domain.SummaryFailure
import io.github.minhhoang2608.devcaption.domain.SummaryStatus
import io.github.minhhoang2608.devcaption.domain.TranscriptExporter
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TranscriptViewModelTest {
  private val dispatcher = UnconfinedTestDispatcher()
  private val repo = FakeSessionRepository()
  private val fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.of("UTC"))
  private val name: (Int) -> String = { "Người ${it + 1}" }
  private val retry = FakeSummaryRetry()
  private lateinit var vm: TranscriptViewModel

  @BeforeEach
  fun setUp() {
    Dispatchers.setMain(dispatcher)
    vm = TranscriptViewModel(1, repo, SpeakerLabels("Người %d"), "Tôi", fmt, retry)
  }

  @AfterEach
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private suspend fun detail() = repo.session(1).first() as SessionDetail

  @Test
  fun stateHasSummaryAndAllSegmentsInOrder() =
    runTest(dispatcher) {
      vm.state.launchIn(backgroundScope)
      val s = vm.state.value
      assertEquals("Sprint planning", s.summary?.title)
      assertEquals(listOf(1L, 2L), s.segments.map { it.id })
      assertEquals(false, s.missing)
    }

  @Test
  fun searchFiltersDiacriticFree_blankRestores() =
    runTest(dispatcher) {
      vm.state.launchIn(backgroundScope)
      vm.onQueryChange("trien khai")
      assertEquals(listOf(2L), vm.state.value.segments.map { it.id })
      vm.onQueryChange("")
      assertEquals(listOf(1L, 2L), vm.state.value.segments.map { it.id })
    }

  @Test
  fun renameTrimsTheTitle_andIgnoresABlankOne() =
    runTest(dispatcher) {
      vm.state.launchIn(backgroundScope)
      vm.rename("  Retro  ")
      assertEquals("Retro", vm.state.value.summary?.title)
      vm.rename("   ")
      assertEquals("Retro", vm.state.value.summary?.title)
      assertEquals("Retro", repo.sessions("").first().single().title)
    }

  @Test
  fun exportMarkdown() =
    runTest(dispatcher) {
      vm.export(ExportFormat.Md)
      val r = vm.exportRequests.first()
      assertEquals(TranscriptExporter.toMarkdown(detail(), name, fmt), r.content)
      assertEquals("text/markdown", r.format.mime)
      assertEquals("Sprint-planning.md", r.fileName)
    }

  @Test
  fun exportTextIsFullEvenWhileSearching() =
    runTest(dispatcher) {
      vm.state.launchIn(backgroundScope)
      vm.onQueryChange("trien khai")
      vm.export(ExportFormat.Txt)
      val r = vm.exportRequests.first()
      assertEquals(TranscriptExporter.toText(detail(), name, fmt), r.content)
      assertEquals("text/plain", r.format.mime)
      assertEquals("Sprint-planning.txt", r.fileName)
    }

  @Test
  fun renamedSpeakerShowsCustomName_andUpdatesLive() =
    runTest(dispatcher) {
      vm.state.launchIn(backgroundScope)
      assertEquals("Người 1", vm.state.value.speakerNames[0])
      repo.saveSpeaker(1, 0, SpeakerInfo(name = "Sarah"))
      assertEquals("Sarah", vm.state.value.speakerNames[0])
      repo.saveSpeaker(1, 0, SpeakerInfo(name = "  "))
      assertEquals("Người 1", vm.state.value.speakerNames[0])
    }

  @Test
  fun meSpeakerIsToiUnlessNamed() =
    runTest(dispatcher) {
      vm.state.launchIn(backgroundScope)
      repo.saveSpeaker(1, 0, SpeakerInfo(isMe = true))
      assertEquals("Tôi", vm.state.value.speakerNames[0])
      repo.saveSpeaker(1, 0, SpeakerInfo(name = "Bob", isMe = true))
      assertEquals("Bob", vm.state.value.speakerNames[0])
    }

  @Test
  fun exportIncludesReadySummary() =
    runTest(dispatcher) {
      repo.saveSummary(1, "Tóm lại: `kubectl get pods`")
      vm.export(ExportFormat.Md)
      val r = vm.exportRequests.first()
      assertTrue(r.content.contains("## Tóm tắt"))
      assertTrue(r.content.contains("Tóm lại: `kubectl get pods`"))
    }

  @Test
  fun exportUsesCustomNames() =
    runTest(dispatcher) {
      repo.saveSpeaker(1, 0, SpeakerInfo(name = "Sarah"))
      val requests = mutableListOf<ExportRequest>()
      backgroundScope.launch { vm.exportRequests.collect { requests += it } }
      vm.export(ExportFormat.Txt)
      vm.export(ExportFormat.Md)
      assertEquals(2, requests.size)
      requests.forEach {
        assertTrue(it.content.contains("Sarah"))
        assertFalse(it.content.contains("Người 1"))
      }
    }

  @Test
  fun meSpeakerExportsAsToi() =
    runTest(dispatcher) {
      vm.state.launchIn(backgroundScope)
      repo.saveSpeaker(1, 1, SpeakerInfo(isMe = true))
      assertEquals("Tôi", vm.state.value.speakerNames[1])
      val requests = mutableListOf<ExportRequest>()
      backgroundScope.launch { vm.exportRequests.collect { requests += it } }
      vm.export(ExportFormat.Txt)
      vm.export(ExportFormat.Md)
      assertEquals(2, requests.size)
      requests.forEach {
        assertTrue(it.content.contains("Tôi"))
        assertTrue(it.content.contains("We deploy to staging on Friday."))
        assertFalse(it.content.contains("Người 2"))
      }
    }

  @Test
  fun summaryState_followsTheRepository_andRetryGoesThroughTheInterface() =
    runTest(dispatcher) {
      vm.state.launchIn(backgroundScope)
      assertEquals(SummaryStatus.NONE, vm.state.value.summaryState.status)
      repo.saveSummary(1, "Tóm tắt")
      assertEquals(SummaryStatus.READY, vm.state.value.summaryState.status)
      assertEquals("Tóm tắt", vm.state.value.summaryState.text)
      assertTrue(retry.calls.isEmpty())
      vm.retrySummary()
      assertEquals(listOf(1L), retry.calls)
    }

  private fun newVm(r: FakeSummaryRetry) =
    TranscriptViewModel(1, repo, SpeakerLabels("Người %d"), "Tôi", fmt, r)

  @Test
  fun stalePending_withCaptions_retriesOnceOnOpen() =
    runTest(dispatcher) {
      repo.setSummaryPending(1)
      val r = FakeSummaryRetry()
      newVm(r)
      assertEquals(listOf(1L), r.calls)
    }

  @Test
  fun none_makesNoCallOnOpen() =
    runTest(dispatcher) {
      val r = FakeSummaryRetry()
      newVm(r)
      advanceUntilIdle()
      assertTrue(r.calls.isEmpty())
    }

  @Test
  fun ready_makesNoCallOnOpen() =
    runTest(dispatcher) {
      repo.saveSummary(1, "Tóm tắt")
      val r = FakeSummaryRetry()
      newVm(r)
      advanceUntilIdle()
      assertTrue(r.calls.isEmpty())
    }

  @Test
  fun failed_makesNoCallOnOpen() =
    runTest(dispatcher) {
      repo.saveSummaryFailure(1, SummaryFailure.NO_NETWORK)
      val r = FakeSummaryRetry()
      newVm(r)
      advanceUntilIdle()
      assertTrue(r.calls.isEmpty())
    }

  @Test
  fun pendingWithoutCaptions_makesNoCallOnOpen() =
    runTest(dispatcher) {
      val empty = FakeSessionRepository.empty()
      val id = empty.startSession(0)
      empty.finishSession(id, 10)
      empty.setSummaryPending(id)
      val r = FakeSummaryRetry()
      TranscriptViewModel(id, empty, SpeakerLabels("Người %d"), "Tôi", fmt, r)
      advanceUntilIdle()
      assertTrue(r.calls.isEmpty())
    }

  @Test
  fun stalePending_withRealCoordinator_endsReadyWithoutATap() =
    runTest(dispatcher) {
      repo.setSummaryPending(1)
      val summarizer = FakeSessionSummarizer()
      val coordinator = SessionSummaryCoordinator(repo, summarizer, backgroundScope)
      val vm2 =
        TranscriptViewModel(1, repo, SpeakerLabels("Người %d"), "Tôi", fmt, coordinator::retry)
      vm2.state.launchIn(backgroundScope)
      advanceUntilIdle()
      assertEquals(SummaryStatus.READY, vm2.state.value.summaryState.status)
      assertEquals(FakeSessionSummarizer.FIXTURE_TEXT, vm2.state.value.summaryState.text)
      assertEquals(1, summarizer.calls.size)
    }

  @Test
  fun activeRun_isNotRestartedOnOpen() =
    runTest(dispatcher) {
      val gate = CompletableDeferred<Unit>()
      val calls = AtomicInteger()
      val summarizer =
        object : SessionSummarizer {
          override suspend fun summarize(session: SessionDetail): SummarizeResult {
            calls.incrementAndGet()
            gate.await()
            return SummarizeResult.Success("xong")
          }
        }
      val coordinator = SessionSummaryCoordinator(repo, summarizer, backgroundScope)
      coordinator.onSessionStopped(1)
      advanceUntilIdle()
      assertEquals(SummaryStatus.PENDING, repo.observeSummary(1).first()?.status)
      val vm2 =
        TranscriptViewModel(1, repo, SpeakerLabels("Người %d"), "Tôi", fmt, coordinator::retry)
      vm2.state.launchIn(backgroundScope)
      advanceUntilIdle()
      assertEquals(1, calls.get())
      gate.complete(Unit)
      advanceUntilIdle()
      assertEquals(1, calls.get())
      assertEquals(SummaryStatus.READY, vm2.state.value.summaryState.status)
    }

  @Test
  fun hasCaptions_ignoresTheSearchQuery() =
    runTest(dispatcher) {
      vm.state.launchIn(backgroundScope)
      vm.onQueryChange("zzzz-no-match")
      assertTrue(vm.state.value.segments.isEmpty())
      assertTrue(vm.state.value.hasCaptions)
    }

  @Test
  fun canDelete_isFalseOnlyWhileThisSessionIsRecorded() =
    runTest(dispatcher) {
      val recording = MutableStateFlow<Long?>(null)
      val v = TranscriptViewModel(1, repo, SpeakerLabels("Người %d"), "Tôi", fmt, retry, recording)
      v.state.launchIn(backgroundScope)
      assertTrue(v.state.value.canDelete)
      recording.value = 2
      assertTrue(v.state.value.canDelete)
      recording.value = 1
      assertFalse(v.state.value.canDelete)
      recording.value = null
      assertTrue(v.state.value.canDelete)
    }
}
