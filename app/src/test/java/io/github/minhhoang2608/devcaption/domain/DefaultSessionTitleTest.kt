package io.github.minhhoang2608.devcaption.domain

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class DefaultSessionTitleTest {
  private val vn = ZoneId.of("Asia/Ho_Chi_Minh")

  @Test
  fun stampUsesDayMonthYearAndTwentyFourHourTimeInTheZone() {
    val millis = Instant.parse("2026-12-10T23:57:00Z").toEpochMilli()
    assertEquals("11/12/2026 06:57", defaultSessionStamp(millis, vn))
    assertEquals("10/12/2026 23:57", defaultSessionStamp(millis, ZoneId.of("UTC")))
  }
}
