package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.SessionDetail
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import io.github.minhhoang2608.devcaption.domain.SummarizeResult
import io.github.minhhoang2608.devcaption.domain.SummaryFailure
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FakeSessionSummarizerTest {
  private val session = SessionDetail(SessionSummary(1, "S", 0, 0, 0, 0), emptyList())

  @Test
  fun returnsFixtureTextByDefault() = runTest {
    val fake = FakeSessionSummarizer()
    assertEquals(
      SummarizeResult.Success(FakeSessionSummarizer.FIXTURE_TEXT),
      fake.summarize(session),
    )
    assertEquals(listOf(session), fake.calls)
  }

  @Test
  fun returnsEachConfiguredFailure() = runTest {
    val fake = FakeSessionSummarizer()
    for (reason in SummaryFailure.entries) {
      fake.failure = reason
      assertEquals(SummarizeResult.Failure(reason), fake.summarize(session))
    }
    fake.failure = null
    assertEquals(
      SummarizeResult.Success(FakeSessionSummarizer.FIXTURE_TEXT),
      fake.summarize(session),
    )
  }
}
