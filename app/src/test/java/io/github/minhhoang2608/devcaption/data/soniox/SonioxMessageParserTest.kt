package io.github.minhhoang2608.devcaption.data.soniox

import io.github.minhhoang2608.devcaption.domain.SpeechEvent
import io.github.minhhoang2608.devcaption.domain.SpeechFailureKind
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SonioxMessageParserTest {
  private fun tok(text: String, final: Boolean, speaker: String? = "1") =
    """{"text":"$text","is_final":$final""" + (speaker?.let { ""","speaker":"$it"""" } ?: "") + "}"

  private fun msg(vararg tokens: String) = """{"tokens":[${tokens.joinToString(",")}]}"""

  @Test
  fun interimThenFinalSentence() {
    val a = SonioxTranscriptAssembler()
    assertEquals(
      listOf(SpeechEvent.Interim("Can we move the release", 0)),
      a.accept(msg(tok("Can we move", false), tok(" the release", false))).events,
    )
    val out =
      a.accept(msg(tok("Can we move", true), tok(" the release", true), tok(" to Thursday?", true)))
    assertEquals(listOf(SpeechEvent.Final("Can we move the release to Thursday?", 0)), out.events)
  }

  @Test
  fun interimWithoutSpeakerLabelHasUnknownSpeaker() {
    val a = SonioxTranscriptAssembler()
    assertEquals(
      listOf(SpeechEvent.Interim("Hello", null)),
      a.accept(msg(tok("Hello", false, null))).events,
    )
  }

  @Test
  fun interimSpeakerIsTheNewestLabelledToken() {
    val a = SonioxTranscriptAssembler()
    a.accept(msg(tok("Hi.", true, "1")))
    assertEquals(
      listOf(SpeechEvent.Interim("I can pick", 1)),
      a.accept(msg(tok("I can", true, "2"), tok(" pick", false, null))).events,
    )
    assertEquals(
      listOf(SpeechEvent.Interim("I can pick that", 0)),
      a.accept(msg(tok(" pick that", false, "1"))).events,
    )
  }

  @Test
  fun unchangedInterimIsNotRepeated() {
    val a = SonioxTranscriptAssembler()
    a.accept(msg(tok("Hello", false)))
    assertTrue(a.accept(msg(tok("Hello", false))).events.isEmpty())
  }

  @Test
  fun speakersMapToStableZeroBasedIndices() {
    val a = SonioxTranscriptAssembler()
    assertEquals(listOf(SpeechEvent.Final("Hi.", 0)), a.accept(msg(tok("Hi.", true, "2"))).events)
    assertEquals(
      listOf(SpeechEvent.Final("Hello.", 1)),
      a.accept(msg(tok("Hello.", true, "1"))).events,
    )
    assertEquals(
      listOf(SpeechEvent.Final("Again.", 0)),
      a.accept(msg(tok("Again.", true, "2"))).events,
    )
  }

  @Test
  fun missingSpeakerIsZero() {
    val a = SonioxTranscriptAssembler()
    assertEquals(listOf(SpeechEvent.Final("Ok.", 0)), a.accept(msg(tok("Ok.", true, null))).events)
  }

  @Test
  fun speakerChangeSplitsSentence() {
    val a = SonioxTranscriptAssembler()
    val out =
      a.accept(msg(tok("So we", true, "1"), tok(" yes", true, "2"), tok(" sure.", true, "2")))
    assertEquals(
      listOf(SpeechEvent.Final("So we", 0), SpeechEvent.Final("yes sure.", 1)),
      out.events,
    )
  }

  @Test
  fun endTokenFlushes() {
    val a = SonioxTranscriptAssembler()
    val out = a.accept(msg(tok("no punctuation", true), tok("<end>", true)))
    assertEquals(listOf(SpeechEvent.Final("no punctuation", 0)), out.events)
  }

  @Test
  fun finishedFlushesPending() {
    val a = SonioxTranscriptAssembler()
    a.accept(msg(tok("Tail", true)))
    val out = a.accept("""{"finished":true,"tokens":[]}""")
    assertTrue(out.finished)
    assertEquals(listOf(SpeechEvent.Final("Tail", 0)), out.events)
  }

  @Test
  fun errorsMapByTypeAndCode() {
    fun kind(json: String) = SonioxTranscriptAssembler().accept(json).failure!!.kind
    assertEquals(
      SpeechFailureKind.AuthRejected,
      kind("""{"tokens":[],"error_code":401,"error_type":"unauthenticated","error_message":"x"}"""),
    )
    assertEquals(
      SpeechFailureKind.AuthRejected,
      kind("""{"tokens":[],"error_code":403,"error_type":"permission_denied"}"""),
    )
    assertEquals(
      SpeechFailureKind.QuotaExhausted,
      kind("""{"tokens":[],"error_code":402,"error_type":"organization_balance_exhausted"}"""),
    )
    assertEquals(
      SpeechFailureKind.QuotaExhausted,
      kind("""{"tokens":[],"error_code":402,"error_type":"project_monthly_budget_exhausted"}"""),
    )
    assertEquals(
      SpeechFailureKind.Network,
      kind("""{"tokens":[],"error_code":408,"error_type":"request_timeout"}"""),
    )
  }

  @Test
  fun errorReasonDoesNotEchoMessageText() {
    val f =
      SonioxTranscriptAssembler()
        .accept(
          """{"tokens":[],"error_code":401,"error_type":"unauthenticated","error_message":"bad key sk-secret"}"""
        )
        .failure!!
    assertNotNull(f)
    assertFalse(f.reason.contains("sk-secret"))
  }

  @Test
  fun garbageIsIgnored() {
    assertEquals(SonioxOutput(), SonioxTranscriptAssembler().accept("not json"))
  }
}
