package io.github.minhhoang2608.devcaption.domain

/** Turns a finished session transcript into a Vietnamese summary. */
interface SessionSummarizer {
  suspend fun summarize(session: SessionDetail): SummarizeResult
}

sealed interface SummarizeResult {
  data class Success(val text: String) : SummarizeResult

  data class Failure(val reason: SummaryFailure) : SummarizeResult
}
