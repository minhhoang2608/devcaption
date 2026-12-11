package io.github.minhhoang2608.devcaption.data.deepgram

import io.github.minhhoang2608.devcaption.domain.SpeechEvent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

internal fun results(isFinal: Boolean, transcript: String, speakers: List<Int>? = null): String {
  val words = speakers?.joinToString(",") { """{"word":"w","speaker":$it}""" }
  val wordsJson = if (words == null) "" else ""","words":[$words]"""
  return """{"type":"Results","is_final":$isFinal,"channel":{"alternatives":[{"transcript":"$transcript"$wordsJson}]}}"""
}

class DeepgramMessageParserTest {
  @Test
  fun interim() {
    assertEquals(
      SpeechEvent.Interim("Can we move"),
      DeepgramMessageParser.parse(results(false, " Can we move ")),
    )
  }

  @Test
  fun interimWithDiarizedWordsCarriesSpeaker() {
    assertEquals(
      SpeechEvent.Interim("I can pick", 1),
      DeepgramMessageParser.parse(results(false, "I can pick", listOf(1, 1, 0))),
    )
  }

  @Test
  fun finalWithMajoritySpeaker() {
    assertEquals(
      SpeechEvent.Final("Hi there", 1),
      DeepgramMessageParser.parse(results(true, "Hi there", listOf(0, 1, 1))),
    )
  }

  @Test
  fun tieGoesToFirstSpeakerToReachMax() {
    assertEquals(
      SpeechEvent.Final("a b c d", 2),
      DeepgramMessageParser.parse(results(true, "a b c d", listOf(2, 1, 2, 1))),
    )
  }

  @Test
  fun missingWordsMeansSpeakerZero() {
    assertEquals(SpeechEvent.Final("ok", 0), DeepgramMessageParser.parse(results(true, "ok")))
  }

  @Test
  fun emptyTranscriptIgnored() {
    assertNull(DeepgramMessageParser.parse(results(true, "  ", listOf(0))))
  }

  @Test
  fun utteranceEndBecomesEvent() {
    assertEquals(
      SpeechEvent.UtteranceEnd,
      DeepgramMessageParser.parse("""{"type":"UtteranceEnd","last_word_end":2.5}"""),
    )
  }

  @Test
  fun otherMessagesAndMalformedJsonIgnored() {
    assertNull(DeepgramMessageParser.parse("""{"type":"Metadata","request_id":"x"}"""))
    assertNull(DeepgramMessageParser.parse("""{"type":"SpeechStarted"}"""))
    assertNull(DeepgramMessageParser.parse("not json"))
    assertNull(DeepgramMessageParser.parse("""{"type":"Results","channel":[]}"""))
  }
}
