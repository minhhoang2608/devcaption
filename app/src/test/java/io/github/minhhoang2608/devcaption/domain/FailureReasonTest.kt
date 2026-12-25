package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class FailureReasonTest {
  @Test
  fun classifiesStatuses() {
    val table =
      mapOf(
        400 to FailureReason.BadRequest,
        402 to FailureReason.NoCredit,
        403 to FailureReason.NotAllowed,
        429 to FailureReason.RateLimited,
        500 to FailureReason.Server,
        503 to FailureReason.Server,
        401 to FailureReason.Other,
        404 to FailureReason.Other,
        408 to FailureReason.Other,
      )
    table.forEach { (status, reason) ->
      assertEquals(reason, FailureReason.classify(status, false))
    }
    assertEquals(FailureReason.Timeout, FailureReason.classify(null, true))
    assertEquals(FailureReason.Other, FailureReason.classify(null, false))
  }

  @Test
  fun statusOfTypedFailures() {
    assertEquals(429, httpStatusOf(RateLimited()))
    assertEquals(402, httpStatusOf(NoCredit()))
    assertEquals(401, httpStatusOf(InvalidKey()))
    assertEquals(404, httpStatusOf(ModelNotFound()))
    assertEquals(400, httpStatusOf(ModelNotFound(400)))
    assertEquals(503, httpStatusOf(ServerError(503)))
    assertNull(httpStatusOf(ServerError(0)))
    assertNull(httpStatusOf(Timeout()))
  }

  @Test
  fun failedAttemptLineFormat() {
    assertEquals(
      "failed model=m:free status=429 reason=rate_limited",
      FailedAttempt("m:free", 429, FailureReason.RateLimited).line(),
    )
    assertEquals(
      "failed model=m status=- reason=timeout",
      FailedAttempt("m", null, FailureReason.Timeout).line(),
    )
  }
}
