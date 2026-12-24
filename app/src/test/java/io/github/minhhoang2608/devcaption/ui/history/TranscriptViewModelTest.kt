package io.github.minhhoang2608.devcaption.ui.history

import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSummaryRetry
import io.github.minhhoang2608.devcaption.domain.SessionDetail
import io.github.minhhoang2608.devcaption.domain.SpeakerInfo
import io.github.minhhoang2608.devcaption.domain.SpeakerLabels
import io.github.minhhoang2608.devcaption.domain.SummaryFailure
import io.github.minhhoang2608.devcaption.domain.SummaryStatus
import io.github.minhhoang2608.devcaption.domain.TranscriptExporter
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
  fun readyFailedAndNone_makeNoCallOnOpen() =
    runTest(dispatcher) {
      val none = FakeSummaryRetry()
      newVm(none)
      repo.saveSummary(1, "Tóm tắt")
      val ready = FakeSummaryRetry()
      newVm(ready)
      repo.saveSummaryFailure(1, SummaryFailure.NO_NETWORK)
      val failed = FakeSummaryRetry()
      newVm(failed)
      assertTrue(none.calls.isEmpty() && ready.calls.isEmpty() && failed.calls.isEmpty())
    }

  @Test
  fun hasCaptions_ignoresTheSearchQuery() =
    runTest(dispatcher) {
      vm.state.launchIn(backgroundScope)
      vm.onQueryChange("zzzz-no-match")
      assertTrue(vm.state.value.segments.isEmpty())
      assertTrue(vm.state.value.hasCaptions)
    }
}
