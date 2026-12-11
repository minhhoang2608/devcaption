package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LiveContractsTest {
  @Test
  fun noKeyLikeTextInAnyType() {
    val all: List<Any> =
      listOf(
        Caption(1, 0, "hi", "chào", CaptionSource.Online, false),
        SpeechEvent.Interim("a"),
        SpeechEvent.Final("b", 1),
        SpeechEvent.UtteranceEnd,
        SpeechEvent.Failed("c"),
        ListenState.Idle,
        ListenState.Listening,
        ListenState.Paused,
        CaptionSource.Online,
        CaptionSource.Offline,
      )
    val bad = listOf("sk-or-", "Token ", "Bearer", "api_key")
    for (o in all) for (b in bad) assertFalse(o.toString().contains(b), o.toString())
  }

  @Test
  fun failedRetryableOnlyForNetwork() {
    for (kind in SpeechFailureKind.values()) {
      val expected =
        when (kind) {
          SpeechFailureKind.Network -> true
          SpeechFailureKind.AuthRejected -> false
          SpeechFailureKind.QuotaExhausted -> false
        }
      assertEquals(expected, SpeechEvent.Failed("r", kind).retryable)
    }
  }

  @Test
  fun failedDefaultsToNetwork() {
    val f = SpeechEvent.Failed("r")
    assertEquals(SpeechFailureKind.Network, f.kind)
    assertTrue(f.retryable)
  }
}
