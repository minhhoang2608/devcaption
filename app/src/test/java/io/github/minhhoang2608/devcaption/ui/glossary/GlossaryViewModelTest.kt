package io.github.minhhoang2608.devcaption.ui.glossary

import io.github.minhhoang2608.devcaption.data.fake.FakeGlossaryFileIo
import io.github.minhhoang2608.devcaption.data.fake.FakeGlossaryRepository
import io.github.minhhoang2608.devcaption.domain.GlossaryEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GlossaryViewModelTest {
  private val dispatcher = StandardTestDispatcher()
  private lateinit var repo: FakeGlossaryRepository
  private lateinit var vm: GlossaryViewModel
  private val fileIo = FakeGlossaryFileIo()

  @BeforeEach
  fun setUp() {
    Dispatchers.setMain(dispatcher)
    repo = FakeGlossaryRepository()
    vm = GlossaryViewModel(repo, fileIo, debounceMillis = 300)
  }

  @AfterEach fun tearDown() = Dispatchers.resetMain()

  private fun TestScope.collect() = vm.state.launchIn(backgroundScope).also { runCurrent() }

  private fun TestScope.search(q: String): List<String> {
    vm.onEvent(GlossaryEvent.QueryChanged(q))
    advanceTimeBy(301)
    runCurrent()
    return vm.state.value.entries.map { it.term }
  }

  @Test
  fun search_isCaseAndDiacriticInsensitive() =
    runTest(dispatcher) {
      collect()
      assertEquals(setOf("deploy", "triển khai"), search("trien khai").toSet())
      assertEquals(setOf("deploy", "triển khai"), search("TRIỂN KHAI").toSet())
      assertEquals(setOf("deploy", "triển khai"), search("Deploy").toSet())
      assertEquals(6, search("").size)
    }

  @Test
  fun totalCount_ignoresQuery_andTracksAddDelete() =
    runTest(dispatcher) {
      collect()
      assertEquals(6, vm.state.value.totalCount)
      search("trien khai")
      assertEquals(6, vm.state.value.totalCount)
      assertTrue(vm.state.value.entries.size < 6)
      vm.onEvent(GlossaryEvent.AddClicked)
      vm.onEvent(GlossaryEvent.TermChanged("rollback"))
      vm.onEvent(GlossaryEvent.Save)
      advanceUntilIdle()
      assertEquals(7, vm.state.value.totalCount)
      vm.onEvent(GlossaryEvent.Delete(repo.all().first { it.term == "rollback" }))
      advanceUntilIdle()
      assertEquals(6, vm.state.value.totalCount)
    }

  @Test
  fun search_unknownQuery_isEmpty() =
    runTest(dispatcher) {
      collect()
      assertTrue(search("zzz").isEmpty())
    }

  @Test
  fun search_isDebounced() =
    runTest(dispatcher) {
      collect()
      vm.onEvent(GlossaryEvent.QueryChanged("zzz"))
      advanceTimeBy(100)
      runCurrent()
      assertEquals(6, vm.state.value.entries.size)
      advanceTimeBy(250)
      runCurrent()
      assertTrue(vm.state.value.entries.isEmpty())
    }

  @Test
  fun save_newEntry_isStoredAndEditorCloses() =
    runTest(dispatcher) {
      collect()
      vm.onEvent(GlossaryEvent.AddClicked)
      vm.onEvent(GlossaryEvent.TermChanged(" hotfix "))
      vm.onEvent(GlossaryEvent.TranslationChanged("bản vá nóng"))
      vm.onEvent(GlossaryEvent.KeepEnglishChanged(false))
      vm.onEvent(GlossaryEvent.NoteChanged("gấp"))
      vm.onEvent(GlossaryEvent.Save)
      advanceUntilIdle()
      val saved = repo.all().single { it.term == "hotfix" }
      assertEquals("bản vá nóng", saved.translation)
      assertEquals(false, saved.keepEnglish)
      assertEquals("gấp", saved.note)
      assertNull(vm.state.value.editor)
    }

  @Test
  fun save_edit_updatesSameId() =
    runTest(dispatcher) {
      collect()
      val deploy = repo.all().first { it.term == "deploy" }
      vm.onEvent(GlossaryEvent.EditClicked(deploy))
      vm.onEvent(GlossaryEvent.TranslationChanged("phát hành"))
      vm.onEvent(GlossaryEvent.Save)
      advanceUntilIdle()
      val after = repo.all().first { it.id == deploy.id }
      assertEquals("phát hành", after.translation)
      assertEquals(6, repo.all().size)
      assertNull(vm.state.value.editor)
    }

  @Test
  fun save_blankTerm_isRejected() =
    runTest(dispatcher) {
      collect()
      vm.onEvent(GlossaryEvent.AddClicked)
      vm.onEvent(GlossaryEvent.TermChanged("   "))
      vm.onEvent(GlossaryEvent.Save)
      advanceUntilIdle()
      assertEquals(EditorError.EMPTY_TERM, vm.state.value.editor?.error)
      assertEquals(6, repo.all().size)
    }

  @Test
  fun save_duplicateTerm_isRejected() =
    runTest(dispatcher) {
      collect()
      vm.onEvent(GlossaryEvent.AddClicked)
      vm.onEvent(GlossaryEvent.TermChanged("Deploy "))
      vm.onEvent(GlossaryEvent.Save)
      advanceUntilIdle()
      assertEquals(EditorError.DUPLICATE_TERM, vm.state.value.editor?.error)
      assertEquals(6, repo.all().size)
    }

  @Test
  fun save_editWithoutChangingTerm_isNotDuplicate() =
    runTest(dispatcher) {
      collect()
      vm.onEvent(GlossaryEvent.EditClicked(repo.all().first { it.term == "deploy" }))
      vm.onEvent(GlossaryEvent.Save)
      advanceUntilIdle()
      assertNull(vm.state.value.editor)
    }

  @Test
  fun delete_emitsUndo_andUndoRestoresSameId() =
    runTest(dispatcher) {
      collect()
      val effects = mutableListOf<GlossaryEffect>()
      vm.effects.onEach { effects += it }.launchIn(backgroundScope)
      val entry: GlossaryEntry = repo.all().first { it.term == "backlog" }
      vm.onEvent(GlossaryEvent.Delete(entry))
      advanceUntilIdle()
      assertTrue(repo.all().none { it.id == entry.id })
      assertEquals(GlossaryEffect.ShowUndo(entry), effects.single())
      vm.onEvent(GlossaryEvent.Undo(entry))
      advanceUntilIdle()
      assertNotNull(repo.all().firstOrNull { it.id == entry.id })
      assertTrue(vm.state.value.entries.any { it.id == entry.id })
    }

  @Test
  fun delete_withoutUndo_staysDeleted() =
    runTest(dispatcher) {
      collect()
      val entry = repo.all().first()
      vm.onEvent(GlossaryEvent.Delete(entry))
      advanceUntilIdle()
      assertEquals(5, repo.all().size)
    }

  private fun TestScope.settle() {
    advanceUntilIdle()
    runCurrent()
    advanceUntilIdle()
  }

  private fun TestScope.effects(): MutableList<GlossaryEffect> {
    val list = mutableListOf<GlossaryEffect>()
    vm.effects.onEach { list += it }.launchIn(backgroundScope)
    runCurrent()
    return list
  }

  @Test
  fun export_thenImport_roundTripsWithoutDuplicates() =
    runTest(dispatcher) {
      val effects = effects()
      val n = repo.all().size
      vm.onEvent(GlossaryEvent.ExportFilePicked("f"))
      settle()
      val text = fileIo.files.getValue("f")
      assertTrue(text.lines().first().startsWith("term,translation,keep_english,note"))
      repo.all().forEach { assertTrue(text.contains(it.term)) }
      assertEquals(GlossaryEffect.ExportDone(n), effects.single())
      effects.clear()
      vm.onEvent(GlossaryEvent.ImportFilePicked("f"))
      settle()
      assertEquals(GlossaryEffect.ImportDone(n, n, 0), effects.single())
      assertEquals(n, repo.all().size)
    }

  @Test
  fun import_mixOfNewAndExisting_countsAddedAndUpdated() =
    runTest(dispatcher) {
      val effects = effects()
      val n = repo.all().size
      val existing = repo.all().first().term
      fileIo.files["f"] =
        "term,translation,keep_english,note\r\n$existing,mới,false,\r\nbrand new,mới,false,\r\n"
      vm.onEvent(GlossaryEvent.ImportFilePicked("f"))
      settle()
      assertEquals(GlossaryEffect.ImportDone(2, 1, 0), effects.single())
      assertEquals(n + 1, repo.all().size)
    }

  @Test
  fun import_badRows_areSkipped() =
    runTest(dispatcher) {
      val effects = effects()
      fileIo.files["f"] = "term,translation,keep_english,note\r\nok,tốt,false,\r\n,thiếu,false,\r\n"
      vm.onEvent(GlossaryEvent.ImportFilePicked("f"))
      settle()
      val done = effects.single() as GlossaryEffect.ImportDone
      assertEquals(1, done.skipped)
    }

  @Test
  fun import_headerOnly_isEmptySuccess() =
    runTest(dispatcher) {
      val effects = effects()
      fileIo.files["f"] = "term,translation,keep_english,note\r\n"
      vm.onEvent(GlossaryEvent.ImportFilePicked("f"))
      settle()
      assertEquals(GlossaryEffect.ImportDone(0, 0, 0), effects.single())
    }

  @Test
  fun import_badHeaderOrUnreadable_failsAndKeepsGlossary() =
    runTest(dispatcher) {
      val effects = effects()
      val before = repo.all()
      fileIo.files["f"] = "foo,bar\r\nx,y\r\n"
      vm.onEvent(GlossaryEvent.ImportFilePicked("f"))
      settle()
      fileIo.failReads = true
      vm.onEvent(GlossaryEvent.ImportFilePicked("f"))
      settle()
      assertEquals(listOf(GlossaryEffect.ImportFailed, GlossaryEffect.ImportFailed), effects)
      assertEquals(before, repo.all())
    }

  @Test
  fun export_writeFails_andCancelEmitsNothing() =
    runTest(dispatcher) {
      val effects = effects()
      vm.onEvent(GlossaryEvent.ImportFilePicked(null))
      vm.onEvent(GlossaryEvent.ExportFilePicked(null))
      settle()
      assertTrue(effects.isEmpty())
      fileIo.failWrites = true
      vm.onEvent(GlossaryEvent.ExportFilePicked("f"))
      settle()
      assertEquals(GlossaryEffect.ExportFailed, effects.single())
    }

  @Test
  fun securityException_isReportedAsFailure_notCrash() =
    runTest(dispatcher) {
      val effects = effects()
      fileIo.failWith = SecurityException("revoked")
      vm.onEvent(GlossaryEvent.ImportFilePicked("f"))
      vm.onEvent(GlossaryEvent.ExportFilePicked("f"))
      settle()
      assertEquals(
        listOf(GlossaryEffect.ImportFailed, GlossaryEffect.ExportFailed),
        effects.toList(),
      )
    }
}
