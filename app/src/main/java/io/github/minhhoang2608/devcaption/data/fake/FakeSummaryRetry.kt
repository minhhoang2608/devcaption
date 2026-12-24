package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.SummaryRetry

/** Records the retries; [onRetry] lets a test drive the repository. */
class FakeSummaryRetry(private val onRetry: (Long) -> Unit = {}) : SummaryRetry {
  private val recorded = mutableListOf<Long>()
  val calls: List<Long>
    get() = recorded.toList()

  override fun retry(sessionId: Long) {
    recorded += sessionId
    onRetry(sessionId)
  }
}
