package io.github.minhhoang2608.devcaption.ui.glossary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.AppContainer
import io.github.minhhoang2608.devcaption.domain.ExportGlossary
import io.github.minhhoang2608.devcaption.domain.GlossaryCsv
import io.github.minhhoang2608.devcaption.domain.GlossaryEntry
import io.github.minhhoang2608.devcaption.domain.GlossaryRepository
import io.github.minhhoang2608.devcaption.domain.ImportGlossary
import io.github.minhhoang2608.devcaption.domain.fold
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class GlossaryViewModel(
  private val repository: GlossaryRepository,
  private val fileIo: GlossaryFileIo,
  debounceMillis: Long = 300,
) : ViewModel() {
  private val importGlossary = ImportGlossary(repository)
  private val exportGlossary = ExportGlossary(repository)
  private val query = MutableStateFlow("")
  private val editor = MutableStateFlow<EditorState?>(null)
  private val effectChannel = Channel<GlossaryEffect>(Channel.BUFFERED)
  val effects = effectChannel.receiveAsFlow()

  private val filter = MutableStateFlow(GlossaryFilter.ALL)
  private val pendingUndo = MutableStateFlow<GlossaryEntry?>(null)
  private var undoTimer: Job? = null
  private val pendingDraft = MutableStateFlow<EditorState?>(null)
  private var draftTimer: Job? = null

  /** The editor as it was when the sheet opened, to tell whether the user changed anything. */
  private var editorInitial: EditorState? = null

  /** The applied (debounced) query with the repository result for it. */
  private val entriesWithQuery =
    query
      .debounce { if (it.isBlank()) 0L else debounceMillis }
      .distinctUntilChanged()
      .flatMapLatest { q -> repository.observe(q).map { q to it } }

  private val totalCount = repository.observe("").map { it.size }

  private val listState =
    combine(query, entriesWithQuery, filter) { q, (applied, list), f ->
      val shown =
        when (f) {
          GlossaryFilter.ALL -> list
          GlossaryFilter.KEEP_EN -> list.filter { it.keepEnglish }
          GlossaryFilter.TRANSLATE_VI -> list.filter { !it.keepEnglish }
        }
      val noResult = applied.trim().takeIf { it.isNotEmpty() && shown.isEmpty() }
      GlossaryUiState(query = q, entries = shown, filter = f, noResultQuery = noResult)
    }

  val state: StateFlow<GlossaryUiState> =
    combine(listState, editor, totalCount, pendingUndo, pendingDraft) { s, ed, total, undo, draft ->
        s.copy(editor = ed, totalCount = total, undo = undo, draft = draft)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GlossaryUiState())

  fun onEvent(event: GlossaryEvent) {
    when (event) {
      is GlossaryEvent.QueryChanged -> query.value = event.query
      is GlossaryEvent.FilterChanged -> filter.value = event.filter
      GlossaryEvent.AddClicked -> openEditor(newEntry())
      is GlossaryEvent.AddTermClicked -> openEditor(newEntry(event.term))
      is GlossaryEvent.EditClicked ->
        openEditor(
          EditorState(
            id = event.entry.id,
            term = event.entry.term,
            translation = event.entry.translation,
            keepEnglish = event.entry.keepEnglish,
            note = event.entry.note.orEmpty(),
          )
        )
      is GlossaryEvent.TermChanged -> editor.update { it?.copy(term = event.value, error = null) }
      is GlossaryEvent.TranslationChanged -> editor.update { it?.copy(translation = event.value) }
      is GlossaryEvent.NoteChanged -> editor.update { it?.copy(note = event.value) }
      is GlossaryEvent.KeepEnglishChanged -> editor.update { it?.copy(keepEnglish = event.value) }
      GlossaryEvent.Save -> save()
      GlossaryEvent.DismissEditor -> dismissEditor()
      GlossaryEvent.ReopenDraft -> reopenDraft()
      GlossaryEvent.DraftDismissed -> clearDraft()
      is GlossaryEvent.Delete -> delete(event.entry)
      GlossaryEvent.DeleteEditing -> deleteEditing()
      GlossaryEvent.Undo -> undo()
      GlossaryEvent.UndoDismissed -> clearUndo()
      is GlossaryEvent.ImportFilePicked -> event.uri?.let(::import)
      is GlossaryEvent.ExportFilePicked -> event.uri?.let(::export)
    }
  }

  private fun openEditor(initial: EditorState) {
    clearDraft()
    editorInitial = initial
    editor.value = initial
  }

  private fun dismissEditor() {
    val current = editor.value
    editor.value = null
    if (current == null || !current.differsFrom(editorInitial)) return
    clearUndo()
    draftTimer?.cancel()
    pendingDraft.value = current.copy(error = null)
    draftTimer =
      viewModelScope.launch {
        delay(DRAFT_MILLIS)
        pendingDraft.value = null
      }
  }

  private fun reopenDraft() {
    val draft = pendingDraft.value ?: return
    clearDraft()
    editor.value = draft
  }

  private fun clearDraft() {
    draftTimer?.cancel()
    draftTimer = null
    pendingDraft.value = null
  }

  private fun EditorState.differsFrom(other: EditorState?) =
    other == null ||
      term != other.term ||
      translation != other.translation ||
      keepEnglish != other.keepEnglish ||
      note != other.note

  private fun deleteEditing() {
    val id = editor.value?.id ?: return
    if (id == 0L) return
    editor.value = null
    viewModelScope.launch {
      // The stored entry, so unsaved edits in the sheet don't end up in the undo.
      repository.all().find { it.id == id }?.let(::delete)
    }
  }

  /** Deletes [entry] and offers to restore it for [UNDO_MILLIS]; only the last one is offered. */
  private fun delete(entry: GlossaryEntry) {
    viewModelScope.launch {
      repository.delete(entry)
      clearDraft()
      undoTimer?.cancel()
      pendingUndo.value = entry
      undoTimer = launch {
        delay(UNDO_MILLIS)
        pendingUndo.value = null
      }
    }
  }

  private fun undo() {
    val entry = pendingUndo.value ?: return
    clearUndo()
    viewModelScope.launch { repository.restore(entry) }
  }

  private fun clearUndo() {
    undoTimer?.cancel()
    undoTimer = null
    pendingUndo.value = null
  }

  /** The kind follows the active filter: otherwise the filter would hide the saved entry. */
  private fun newEntry(term: String = "") =
    EditorState(term = term, keepEnglish = filter.value != GlossaryFilter.TRANSLATE_VI)

  private fun import(uri: String) {
    viewModelScope.launch {
      val result =
        try {
          importGlossary(fileIo.read(uri))
        } catch (e: Exception) {
          if (e is CancellationException) throw e
          effectChannel.send(GlossaryEffect.ImportFailed)
          return@launch
        }
      if (result.errors.any { it.reason == GlossaryCsv.Reason.BAD_HEADER }) {
        effectChannel.send(GlossaryEffect.ImportFailed)
      } else {
        effectChannel.send(
          GlossaryEffect.ImportDone(result.added + result.updated, result.updated, result.skipped)
        )
      }
    }
  }

  private fun export(uri: String) {
    viewModelScope.launch {
      try {
        val result = exportGlossary.export()
        fileIo.write(uri, result.csv)
        effectChannel.send(GlossaryEffect.ExportDone(result.count))
      } catch (e: Exception) {
        if (e is CancellationException) throw e
        effectChannel.send(GlossaryEffect.ExportFailed)
      }
    }
  }

  private fun save() {
    val current = editor.value ?: return
    val term = current.term.trim()
    if (term.isEmpty()) {
      editor.value = current.copy(error = EditorError.EMPTY_TERM)
      return
    }
    viewModelScope.launch {
      val key = term.fold()
      val duplicate = repository.all().any { it.id != current.id && it.term.trim().fold() == key }
      if (duplicate) {
        editor.update { it?.copy(error = EditorError.DUPLICATE_TERM) }
        return@launch
      }
      val entry =
        GlossaryEntry(
          id = current.id,
          term = term,
          translation = current.translation.trim(),
          keepEnglish = current.keepEnglish,
          note = current.note.trim().ifEmpty { null },
        )
      if (current.id == 0L) repository.add(entry) else repository.update(entry)
      editor.value = null
    }
  }

  companion object {
    /** Same as [androidx.compose.material3.SnackbarDuration.Short]. */
    const val UNDO_MILLIS = 4_000L

    /** How long "Mở lại" is offered for an unsaved sheet. */
    const val DRAFT_MILLIS = 5_000L

    fun factory(container: AppContainer) = viewModelFactory {
      initializer { GlossaryViewModel(container.glossaryRepository, container.glossaryFileIo) }
    }
  }
}
