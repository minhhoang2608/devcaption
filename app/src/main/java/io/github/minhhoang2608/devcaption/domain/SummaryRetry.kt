package io.github.minhhoang2608.devcaption.domain

/**
 * Asks for a session's summary to be tried again. Returns at once; the result shows in the flow.
 */
fun interface SummaryRetry {
  fun retry(sessionId: Long)
}
