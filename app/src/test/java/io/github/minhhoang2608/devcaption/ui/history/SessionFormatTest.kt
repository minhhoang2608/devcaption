package io.github.minhhoang2608.devcaption.ui.history

import java.time.ZoneId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SessionFormatTest {
  @Test
  fun startTimeUsesZone() {
    assertEquals(
      "09:00",
      SessionFormat.startTime(1_796_090_400_000L, ZoneId.of("Asia/Ho_Chi_Minh")),
    )
  }

  @Test
  fun durationInWholeMinutes() {
    assertEquals(25, SessionFormat.durationMinutes(1500))
  }
}
