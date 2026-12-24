package io.github.minhhoang2608.devcaption.ui.glossary

import io.github.minhhoang2608.devcaption.domain.GlossaryEntry

enum class EditorError {
  EMPTY_TERM,
  DUPLICATE_TERM,
}

data class EditorState(
  val id: Long = 0,
  val term: String = "",
  val translation: String = "",
  val keepEnglish: Boolean = true,
  val note: String = "",
  val error: EditorError? = null,
)

enum class GlossaryFilter {
  ALL,
  KEEP_EN,
  TRANSLATE_VI,
}

data class GlossaryUiState(
  val query: String = "",
  val entries: List<GlossaryEntry> = emptyList(),
  val editor: EditorState? = null,
  val totalCount: Int = 0,
  val filter: GlossaryFilter = GlossaryFilter.ALL,
  /** The applied (debounced) non-blank query when nothing matches it, else null. */
  val noResultQuery: String? = null,
  /** The last deleted entry while its undo is on offer, else null. */
  val undo: GlossaryEntry? = null,
  /** The dismissed unsaved editor while "Mở lại" is on offer, else null. */
  val draft: EditorState? = null,
)

sealed interface GlossaryEvent {
  data class QueryChanged(val query: String) : GlossaryEvent

  data class FilterChanged(val filter: GlossaryFilter) : GlossaryEvent

  data object AddClicked : GlossaryEvent

  /** Opens the editor for a new entry with [term] filled in. */
  data class AddTermClicked(val term: String) : GlossaryEvent

  data class EditClicked(val entry: GlossaryEntry) : GlossaryEvent

  data class TermChanged(val value: String) : GlossaryEvent

  data class TranslationChanged(val value: String) : GlossaryEvent

  data class NoteChanged(val value: String) : GlossaryEvent

  data class KeepEnglishChanged(val value: Boolean) : GlossaryEvent

  data object Save : GlossaryEvent

  data object DismissEditor : GlossaryEvent

  data class Delete(val entry: GlossaryEntry) : GlossaryEvent

  /** Deletes the stored entry open in the editor and closes the editor. */
  data object DeleteEditing : GlossaryEvent

  data object Undo : GlossaryEvent

  /** The user swiped the delete message away. */
  data object UndoDismissed : GlossaryEvent

  /** The user tapped "Mở lại" on the unsaved-draft message. */
  data object ReopenDraft : GlossaryEvent

  /** The user swiped the unsaved-draft message away. */
  data object DraftDismissed : GlossaryEvent

  /** [uri] is null when the user cancelled the picker. */
  data class ImportFilePicked(val uri: String?) : GlossaryEvent

  data class ExportFilePicked(val uri: String?) : GlossaryEvent
}

sealed interface GlossaryEffect {
  data class ImportDone(val total: Int, val updated: Int, val skipped: Int) : GlossaryEffect

  data class ExportDone(val count: Int) : GlossaryEffect

  data object ImportFailed : GlossaryEffect

  data object ExportFailed : GlossaryEffect
}
