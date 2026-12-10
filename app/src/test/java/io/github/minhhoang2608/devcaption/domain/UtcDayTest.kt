package io.github.minhhoang2608.devcaption.domain

import java.time.Instant
import java.time.OffsetDateTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class UtcDayTest {
  @Test
  fun midnightBoundary() {
    assertEquals("2025-03-01", utcDate(Instant.parse("2025-03-01T23:59:59Z")))
    assertEquals("2025-03-02", utcDate(Instant.parse("2025-03-02T00:00:00Z")))
  }

  @Test
  fun offsetInputUsesUtc() {
    assertEquals(
      "2025-03-01",
      utcDate(OffsetDateTime.parse("2025-03-02T06:59:59+07:00").toInstant()),
    )
  }

  @Test
  fun yearBoundary() {
    assertEquals("2026-12-31", utcDate(Instant.parse("2026-12-31T23:59:59Z")))
    assertEquals("2027-01-01", utcDate(Instant.parse("2027-01-01T00:00:00Z")))
  }

  @Test
  fun remainingNeverNegative() {
    assertEquals(0, remainingCalls(2, 5))
    assertEquals(997, remainingCalls(1000, 3))
  }
}
