package io.github.minhhoang2608.devcaption.ui.history

import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.domain.SessionDetail
import io.github.minhhoang2608.devcaption.domain.TranscriptExporter
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TranscriptViewModelTest {
  private val dispatcher = UnconfinedTestDispatcher()
  private val repo = FakeSessionRepository()
  private val fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.of("UTC"))
  private val name: (Int) -> String = { "Người ${it + 1}" }
  private lateinit var vm: TranscriptViewModel

  @BeforeEach
  fun setUp() {
    Dispatchers.setMain(dispatcher)
    vm = TranscriptViewModel(1, repo, name, fmt)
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
}
