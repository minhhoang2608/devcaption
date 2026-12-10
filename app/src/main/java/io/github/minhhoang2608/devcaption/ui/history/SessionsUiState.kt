package io.github.minhhoang2608.devcaption.ui.history

import io.github.minhhoang2608.devcaption.domain.SessionSummary

data class SessionsUiState(
  val query: String = "",
  val sessions: List<SessionSummary> = emptyList(),
)
