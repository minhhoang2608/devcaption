package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LatencyEntryTest {
  @Test
  fun lineHasTimingsAndEngineOnly() {
    val e = LatencyEntry(12, 2, 1_834, null, CaptionSource.Online, "m:free", null, 1, 9)
    assertEquals(
      "card=12 send=2 wait=1834ms first_token=- first=- source=online model=m:free reason=- " +
        "inflight=1 " +
        "sends_last_min=9 prompt_tokens=- reasoning_tokens=-",
      e.line(),
    )
  }

  @Test
  fun lineNamesTheOfflineReason() {
    val e =
      LatencyEntry(3, 1, 6_000, 6_400, CaptionSource.Offline, null, LiveWarning.Timeout, 0, 18)
    assertEquals(
      "card=3 send=1 wait=6000ms first_token=- first=6400ms source=offline model=- " +
        "reason=Timeout inflight=0 " +
        "sends_last_min=18 prompt_tokens=- reasoning_tokens=-",
      e.line(),
    )
  }

  @Test
  fun lineShowsReportedTokens() {
    val e =
      LatencyEntry(
        5,
        1,
        900,
        1_200,
        CaptionSource.Online,
        "m:free",
        null,
        0,
        3,
        promptTokens = 420,
        reasoningTokens = 0,
      )
    assertEquals(true, e.line().endsWith("prompt_tokens=420 reasoning_tokens=0"))
  }

  @Test
  fun lineShowsTheTimeToTheFirstStreamedText() {
    val e =
      LatencyEntry(
        7,
        1,
        2_400,
        2_600,
        CaptionSource.Online,
        "m:free",
        null,
        0,
        1,
        firstTextMs = 700,
      )
    val start = "card=7 send=1 wait=2400ms first_token=700ms first=2600ms"
    assertEquals(true, e.line().startsWith(start))
  }
}
