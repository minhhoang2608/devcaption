package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.SessionDetail
import io.github.minhhoang2608.devcaption.domain.SessionSummarizer
import io.github.minhhoang2608.devcaption.domain.SummarizeResult
import io.github.minhhoang2608.devcaption.domain.SummaryFailure

/**
 * Returns [FIXTURE_TEXT], or a failure when [failure] is set or [scenario] says so. Records every
 * session it saw.
 */
class FakeSessionSummarizer(
  private val scenario: () -> E2eSummaryScenario = { E2eSummaryScenario.NORMAL }
) : SessionSummarizer {
  @Volatile var failure: SummaryFailure? = null

  private val _calls = java.util.concurrent.CopyOnWriteArrayList<SessionDetail>()
  val calls: List<SessionDetail>
    get() = _calls.toList()

  override suspend fun summarize(session: SessionDetail): SummarizeResult {
    _calls += session
    val failOnce = scenario() == E2eSummaryScenario.FAIL_ONCE && _calls.size == 1
    val reason = failure ?: SummaryFailure.NO_NETWORK.takeIf { failOnce }
    return reason?.let { SummarizeResult.Failure(it) } ?: SummarizeResult.Success(FIXTURE_TEXT)
  }

  companion object {
    const val FIXTURE_TEXT =
      "Tóm tắt: nhóm thống nhất kế hoạch rollback và triển khai lên staging vào thứ Sáu.\n" +
        "```bash\n./gradlew assembleDebug\n```"
  }
}
