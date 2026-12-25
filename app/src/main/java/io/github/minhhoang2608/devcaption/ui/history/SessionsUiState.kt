package io.github.minhhoang2608.devcaption.ui.history

import io.github.minhhoang2608.devcaption.domain.SessionSummary

data class SessionsUiState(
  val query: String = "",
  val sessions: List<SessionSummary> = emptyList(),
  /** When [sessions] were read; decides what "Hôm nay" is. */
  val nowMillis: Long = 0,
  /** Nothing is stored at all. False while loading, searching or filtering. */
  val nothingSaved: Boolean = false,
  /** The session just deleted, whose undo bar is showing. */
  val deletedId: Long? = null,
  /** The session being recorded; it cannot be deleted. */
  val recordingId: Long? = null,
)
