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
  fun addFromNoResult_prefillsTheTerm_andSaves() =
    runTest(dispatcher) {
      collect()
      search("foobar")
      vm.onEvent(GlossaryEvent.AddTermClicked(vm.state.value.noResultQuery!!))
      runCurrent()
      assertEquals(EditorState(term = "foobar"), vm.state.value.editor)
      vm.onEvent(GlossaryEvent.Save)
      advanceUntilIdle()
      assertNull(vm.state.value.editor)
      assertNull(vm.state.value.noResultQuery)
      assertEquals(listOf("foobar"), vm.state.value.entries.map { it.term })
    }

  @Test
  fun prefilledTerm_isStoredWithTheChosenKind() =
    runTest(dispatcher) {
      collect()
      vm.onEvent(GlossaryEvent.AddTermClicked("foobar"))
      vm.onEvent(GlossaryEvent.KeepEnglishChanged(false))
      vm.onEvent(GlossaryEvent.Save)
      advanceUntilIdle()
      val saved = repo.all().single { it.term == "foobar" }
      assertEquals(GlossaryEntry(saved.id, "foobar", "", keepEnglish = false), saved)
    }

  @Test
  fun addFromNoResult_underTranslateVi_savesAnEntryTheFilterShows() =
    runTest(dispatcher) {
      collect()
      vm.onEvent(GlossaryEvent.FilterChanged(GlossaryFilter.TRANSLATE_VI))
      search("foobar")
      vm.onEvent(GlossaryEvent.AddTermClicked(vm.state.value.noResultQuery!!))
      runCurrent()
      assertEquals(EditorState(term = "foobar", keepEnglish = false), vm.state.value.editor)
      vm.onEvent(GlossaryEvent.Save)
      advanceUntilIdle()
      assertEquals(GlossaryFilter.TRANSLATE_VI, vm.state.value.filter)
      assertEquals(listOf("foobar"), vm.state.value.entries.map { it.term })
      assertNull(vm.state.value.noResultQuery)
    }

  @Test
  fun addClicked_preselectsTheKindOfTheFilter() =
    runTest(dispatcher) {
      collect()
      val kinds =
        GlossaryFilter.entries.associateWith {
          vm.onEvent(GlossaryEvent.FilterChanged(it))
          vm.onEvent(GlossaryEvent.AddClicked)
          runCurrent()
          vm.state.value.editor?.keepEnglish
        }
      assertEquals(
        mapOf(
          GlossaryFilter.ALL to true,
          GlossaryFilter.KEEP_EN to true,
          GlossaryFilter.TRANSLATE_VI to false,
        ),
        kinds,
      )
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
  fun deleteEditingClosesEditorDeletesStoredEntryAndOffersUndo() =
    runTest(dispatcher) {
      collect()
      val deploy = repo.all().first { it.term == "deploy" }
      vm.onEvent(GlossaryEvent.EditClicked(deploy))
      vm.onEvent(GlossaryEvent.TranslationChanged("unsaved"))
      vm.onEvent(GlossaryEvent.DeleteEditing)
      runCurrent()
      assertNull(vm.state.value.editor)
      assertTrue(repo.all().none { it.id == deploy.id })
      assertEquals(deploy, vm.state.value.undo)
      vm.onEvent(GlossaryEvent.Undo)
      advanceUntilIdle()
      assertEquals(deploy, repo.all().first { it.id == deploy.id })
    }

  @Test
  fun deleteEditing_onANewEntry_doesNothing() =
    runTest(dispatcher) {
      collect()
      val size = repo.all().size
      vm.onEvent(GlossaryEvent.AddClicked)
      vm.onEvent(GlossaryEvent.DeleteEditing)
      advanceUntilIdle()
      assertEquals(size, repo.all().size)
      assertNull(vm.state.value.undo)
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
      val entry: GlossaryEntry = repo.all().first { it.term == "backlog" }
      vm.onEvent(GlossaryEvent.Delete(entry))
      runCurrent()
      assertTrue(repo.all().none { it.id == entry.id })
      assertEquals(entry, vm.state.value.undo)
      vm.onEvent(GlossaryEvent.Undo)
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

  @Test
  fun import_invalidUtf8_failsAndKeepsGlossary() =
    runTest(dispatcher) {
      val effects = effects()
      val before = repo.all()
      fileIo.failWith = java.nio.charset.MalformedInputException(1)
      vm.onEvent(GlossaryEvent.ImportFilePicked("f"))
      settle()
      assertEquals(listOf(GlossaryEffect.ImportFailed), effects.toList())
      assertEquals(before, repo.all())
    }

  private fun TestScope.filterBy(f: GlossaryFilter): List<String> {
    vm.onEvent(GlossaryEvent.FilterChanged(f))
    runCurrent()
    return vm.state.value.entries.map { it.term }
  }

  private suspend fun seedApi() {
    repo.add(GlossaryEntry(0, "API gateway", "cổng API", keepEnglish = true))
    repo.add(GlossaryEntry(0, "REST api", "api REST", keepEnglish = true))
    repo.add(GlossaryEntry(0, "api key", "khóa api", keepEnglish = false))
  }

  @Test
  fun totalCount_is150_for150Entries() =
    runTest(dispatcher) {
      repeat(144) { repo.add(GlossaryEntry(0, "term $it", "t $it")) }
      collect()
      assertEquals(150, vm.state.value.totalCount)
      search("term 1")
      filterBy(GlossaryFilter.KEEP_EN)
      assertEquals(150, vm.state.value.totalCount)
    }

  @Test
  fun filterKeepEn_andSearchApi_listsOnlyKeepEnMatches() =
    runTest(dispatcher) {
      seedApi()
      collect()
      filterBy(GlossaryFilter.KEEP_EN)
      assertEquals(setOf("API gateway", "REST api"), search("ÁPI").toSet())
    }

  @Test
  fun filterTranslateVi_combinesWithSearch() =
    runTest(dispatcher) {
      seedApi()
      collect()
      filterBy(GlossaryFilter.TRANSLATE_VI)
      assertEquals(listOf("api key"), search("api"))
    }

  @Test
  fun filterAll_isDefault_andFilterChangeIsImmediate() =
    runTest(dispatcher) {
      collect()
      assertEquals(GlossaryFilter.ALL, vm.state.value.filter)
      assertEquals(6, vm.state.value.entries.size)
      assertEquals(listOf("triển khai"), filterBy(GlossaryFilter.KEEP_EN))
      assertEquals(5, filterBy(GlossaryFilter.TRANSLATE_VI).size)
      assertEquals(6, filterBy(GlossaryFilter.ALL).size)
    }

  @Test
  fun noResultQuery_setForUnmatchedSearch_andNullOtherwise() =
    runTest(dispatcher) {
      collect()
      assertNull(vm.state.value.noResultQuery)
      search(" Foobar ")
      assertEquals("Foobar", vm.state.value.noResultQuery)
      search("deploy")
      assertNull(vm.state.value.noResultQuery)
      search("   ")
      assertNull(vm.state.value.noResultQuery)
    }

  @Test
  fun noResultQuery_nullDuringDebounce() =
    runTest(dispatcher) {
      collect()
      vm.onEvent(GlossaryEvent.QueryChanged("foobar"))
      advanceTimeBy(100)
      runCurrent()
      assertNull(vm.state.value.noResultQuery)
      advanceTimeBy(250)
      runCurrent()
      assertEquals("foobar", vm.state.value.noResultQuery)
    }

  @Test
  fun noResultQuery_setWhenFilterHidesAllMatches() =
    runTest(dispatcher) {
      collect()
      filterBy(GlossaryFilter.KEEP_EN)
      search("backlog")
      assertEquals("backlog", vm.state.value.noResultQuery)
    }

  @Test
  fun delete_thenUndo_listsEntryAgainWithIdenticalFields() =
    runTest(dispatcher) {
      repo.add(GlossaryEntry(0, "hotfix", "bản vá nóng", keepEnglish = true, note = "urgent"))
      collect()
      val entry = repo.all().first { it.term == "hotfix" }
      vm.onEvent(GlossaryEvent.Delete(entry))
      runCurrent()
      assertTrue(vm.state.value.entries.none { it.id == entry.id })
      vm.onEvent(GlossaryEvent.Undo)
      advanceUntilIdle()
      assertEquals(entry, vm.state.value.entries.first { it.id == entry.id })
    }

  @Test
  fun undo_expiresAfterWindow_stateClears() =
    runTest(dispatcher) {
      collect()
      val entry = repo.all().first { it.term == "backlog" }
      vm.onEvent(GlossaryEvent.Delete(entry))
      runCurrent()
      assertEquals(entry, vm.state.value.undo)
      advanceTimeBy(GlossaryViewModel.UNDO_MILLIS + 1)
      runCurrent()
      assertNull(vm.state.value.undo)
      vm.onEvent(GlossaryEvent.Undo)
      advanceUntilIdle()
      assertTrue(repo.all().none { it.id == entry.id })
    }

  @Test
  fun secondDelete_replacesPendingUndo_andOldOneIsNeverOffered() =
    runTest(dispatcher) {
      collect()
      val a = repo.all().first { it.term == "backlog" }
      val b = repo.all().first { it.term == "requirement" }
      vm.onEvent(GlossaryEvent.Delete(a))
      runCurrent()
      advanceTimeBy(3_000)
      vm.onEvent(GlossaryEvent.Delete(b))
      runCurrent()
      assertEquals(b, vm.state.value.undo)
      // The first timer would have ended here; the second window is still open.
      advanceTimeBy(2_000)
      runCurrent()
      assertEquals(b, vm.state.value.undo)
      advanceTimeBy(GlossaryViewModel.UNDO_MILLIS)
      runCurrent()
      assertNull(vm.state.value.undo)
      assertTrue(repo.all().none { it.id == a.id || it.id == b.id })
    }

  @Test
  fun undoDismissed_clearsPendingUndo() =
    runTest(dispatcher) {
      collect()
      val entry = repo.all().first { it.term == "backlog" }
      vm.onEvent(GlossaryEvent.Delete(entry))
      runCurrent()
      vm.onEvent(GlossaryEvent.UndoDismissed)
      runCurrent()
      assertNull(vm.state.value.undo)
      vm.onEvent(GlossaryEvent.Undo)
      advanceUntilIdle()
      assertTrue(repo.all().none { it.id == entry.id })
    }

  @Test
  fun undo_afterSameTermAddedAgain_keepsNewTerm() =
    runTest(dispatcher) {
      collect()
      val old = repo.all().first { it.term == "backlog" }
      vm.onEvent(GlossaryEvent.Delete(old))
      runCurrent()
      vm.onEvent(GlossaryEvent.AddClicked)
      vm.onEvent(GlossaryEvent.TermChanged("Backlog"))
      vm.onEvent(GlossaryEvent.TranslationChanged("mới"))
      vm.onEvent(GlossaryEvent.Save)
      runCurrent()
      vm.onEvent(GlossaryEvent.Undo)
      advanceUntilIdle()
      val left = repo.all().filter { it.term.equals("backlog", ignoreCase = true) }
      assertEquals(1, left.size)
      assertEquals("mới", left.single().translation)
    }

  @Test
  fun export_countEqualsExportedEntries() =
    runTest(dispatcher) {
      val effects = effects()
      vm.onEvent(GlossaryEvent.ExportFilePicked("f"))
      settle()
      val rows = fileIo.files.getValue("f").lines().drop(1).count { it.isNotBlank() }
      assertEquals(GlossaryEffect.ExportDone(rows), effects.single())
    }

  private fun TestScope.typeNewEntry() {
    vm.onEvent(GlossaryEvent.AddClicked)
    vm.onEvent(GlossaryEvent.TermChanged("idempotent"))
    vm.onEvent(GlossaryEvent.TranslationChanged("lũy đẳng"))
    runCurrent()
  }

  @Test
  fun dismissAddWithInput_offersDraft() =
    runTest(dispatcher) {
      collect()
      typeNewEntry()
      vm.onEvent(GlossaryEvent.DismissEditor)
      runCurrent()
      assertNull(vm.state.value.editor)
      assertEquals("idempotent", vm.state.value.draft?.term)
      assertEquals("lũy đẳng", vm.state.value.draft?.translation)
    }

  @Test
  fun reopenDraft_restoresTermMeaningKindAndNote() =
    runTest(dispatcher) {
      collect()
      typeNewEntry()
      vm.onEvent(GlossaryEvent.KeepEnglishChanged(false))
      vm.onEvent(GlossaryEvent.NoteChanged("ghi chú"))
      vm.onEvent(GlossaryEvent.DismissEditor)
      runCurrent()
      val draft = vm.state.value.draft
      vm.onEvent(GlossaryEvent.ReopenDraft)
      runCurrent()
      assertEquals(draft, vm.state.value.editor)
      assertEquals(0L, vm.state.value.editor?.id)
      assertEquals(false, vm.state.value.editor?.keepEnglish)
      assertEquals("ghi chú", vm.state.value.editor?.note)
      assertNull(vm.state.value.draft)
    }

  @Test
  fun dismissEditWithChangedMeaning_reopensChangedText() =
    runTest(dispatcher) {
      collect()
      val entry = repo.all().first { it.term == "on-call" }
      vm.onEvent(GlossaryEvent.EditClicked(entry))
      vm.onEvent(GlossaryEvent.TranslationChanged("trực ca mới"))
      vm.onEvent(GlossaryEvent.DismissEditor)
      vm.onEvent(GlossaryEvent.ReopenDraft)
      runCurrent()
      assertEquals(entry.id, vm.state.value.editor?.id)
      assertEquals("trực ca mới", vm.state.value.editor?.translation)
    }

  @Test
  fun dismissAddWithoutInput_offersNoDraft() =
    runTest(dispatcher) {
      collect()
      vm.onEvent(GlossaryEvent.AddClicked)
      vm.onEvent(GlossaryEvent.DismissEditor)
      runCurrent()
      assertNull(vm.state.value.draft)
    }

  @Test
  fun dismissEditWithoutChange_offersNoDraft() =
    runTest(dispatcher) {
      collect()
      vm.onEvent(GlossaryEvent.EditClicked(repo.all().first { it.term == "on-call" }))
      vm.onEvent(GlossaryEvent.DismissEditor)
      runCurrent()
      assertNull(vm.state.value.draft)
    }

  @Test
  fun dismissPrefilledAddUntouched_offersNoDraft() =
    runTest(dispatcher) {
      collect()
      vm.onEvent(GlossaryEvent.AddTermClicked("foobar"))
      vm.onEvent(GlossaryEvent.DismissEditor)
      runCurrent()
      assertNull(vm.state.value.draft)
    }

  @Test
  fun save_offersNoDraft() =
    runTest(dispatcher) {
      collect()
      vm.onEvent(GlossaryEvent.AddClicked)
      vm.onEvent(GlossaryEvent.TermChanged("on-call"))
      vm.onEvent(GlossaryEvent.Save)
      advanceUntilIdle()
      assertEquals(EditorError.DUPLICATE_TERM, vm.state.value.editor?.error)
      vm.onEvent(GlossaryEvent.TermChanged("rollback"))
      vm.onEvent(GlossaryEvent.Save)
      advanceUntilIdle()
      assertNull(vm.state.value.editor)
      assertNull(vm.state.value.draft)
    }

  @Test
  fun draftExpiresAfter5s() =
    runTest(dispatcher) {
      collect()
      typeNewEntry()
      vm.onEvent(GlossaryEvent.DismissEditor)
      runCurrent()
      advanceTimeBy(GlossaryViewModel.DRAFT_MILLIS - 1)
      assertNotNull(vm.state.value.draft)
      advanceTimeBy(2)
      runCurrent()
      assertNull(vm.state.value.draft)
      vm.onEvent(GlossaryEvent.ReopenDraft)
      runCurrent()
      assertNull(vm.state.value.editor)
    }

  @Test
  fun deleteClearsDraft_andDraftClearsUndo() =
    runTest(dispatcher) {
      collect()
      typeNewEntry()
      vm.onEvent(GlossaryEvent.DismissEditor)
      vm.onEvent(GlossaryEvent.Delete(repo.all().first { it.term == "backlog" }))
      runCurrent()
      assertNull(vm.state.value.draft)
      assertNotNull(vm.state.value.undo)
      typeNewEntry()
      vm.onEvent(GlossaryEvent.DismissEditor)
      runCurrent()
      assertNotNull(vm.state.value.draft)
      assertNull(vm.state.value.undo)
    }

  @Test
  fun addClickedDropsDraft() =
    runTest(dispatcher) {
      collect()
      typeNewEntry()
      vm.onEvent(GlossaryEvent.DismissEditor)
      vm.onEvent(GlossaryEvent.AddClicked)
      runCurrent()
      assertNull(vm.state.value.draft)
    }

  @Test
  fun draftDismissed_clearsDraft() =
    runTest(dispatcher) {
      collect()
      typeNewEntry()
      vm.onEvent(GlossaryEvent.DismissEditor)
      vm.onEvent(GlossaryEvent.DraftDismissed)
      runCurrent()
      assertNull(vm.state.value.draft)
    }
}
