package io.github.minhhoang2608.devcaption.ui.history

import io.github.minhhoang2608.devcaption.domain.SessionSummary
import io.github.minhhoang2608.devcaption.domain.SessionSummaryState
import io.github.minhhoang2608.devcaption.domain.TranscriptSegment

data class TranscriptUiState(
  val loading: Boolean = true,
  val summary: SessionSummary? = null,
  val query: String = "",
  val segments: List<TranscriptSegment> = emptyList(),
  val missing: Boolean = false,
  val speakerNames: Map<Int, String> = emptyMap(),
  val summaryState: SessionSummaryState = SessionSummaryState.NONE,
  /** The session has captions at all, whatever the search box filters. */
  val hasCaptions: Boolean = false,
  /** The session can be deleted: it is loaded and not the one being recorded right now. */
  val canDelete: Boolean = false,
)
