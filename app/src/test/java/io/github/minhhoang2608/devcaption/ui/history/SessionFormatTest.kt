package io.github.minhhoang2608.devcaption.ui.history

import io.github.minhhoang2608.devcaption.R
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
  fun underOneMinuteUsesSeconds() {
    for (n in listOf(0, 45, 59)) {
      assertEquals(DurationText(R.string.session_duration_seconds, n), SessionFormat.duration(n))
    }
  }

  @Test
  fun oneMinuteAndMoreUseFlooredMinutes() {
    assertEquals(DurationText(R.string.session_duration, 1), SessionFormat.duration(60))
    assertEquals(DurationText(R.string.session_duration, 12), SessionFormat.duration(750))
    assertEquals(DurationText(R.string.session_duration, 25), SessionFormat.duration(1500))
  }

  @Test
  fun negativeIsClampedToZeroSeconds() {
    assertEquals(DurationText(R.string.session_duration_seconds, 0), SessionFormat.duration(-5))
  }
}
