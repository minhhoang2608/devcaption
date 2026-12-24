package io.github.minhhoang2608.devcaption.domain

/** Lifecycle of a session's AI summary. */
enum class SummaryStatus {
  NONE,
  PENDING,
  READY,
  FAILED,
}

/** Why a summary could not be produced. */
enum class SummaryFailure {
  NO_NETWORK,
  NO_KEY,
  NO_CALLS_LEFT,
  API_ERROR,
  PARTIAL,
}

/**
 * The summary stored with a session. [text] is kept while a retry is pending or failed. [updatedAt]
 * is epoch ms UTC of the last status change; null while [status] is [SummaryStatus.NONE].
 */
data class SessionSummaryState(
  val text: String?,
  val status: SummaryStatus,
  val errorReason: SummaryFailure?,
  val updatedAt: Long?,
) {
  companion object {
    val NONE = SessionSummaryState(null, SummaryStatus.NONE, null, null)
  }
}
