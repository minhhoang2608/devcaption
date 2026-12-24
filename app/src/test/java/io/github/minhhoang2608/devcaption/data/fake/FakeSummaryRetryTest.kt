package io.github.minhhoang2608.devcaption.data.fake

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FakeSummaryRetryTest {
  @Test
  fun recordsEveryCallAndRunsTheHook() {
    val hooked = mutableListOf<Long>()
    val retry = FakeSummaryRetry { hooked += it }
    retry.retry(3)
    retry.retry(3)
    assertEquals(listOf(3L, 3L), retry.calls)
    assertEquals(listOf(3L, 3L), hooked)
  }
}
