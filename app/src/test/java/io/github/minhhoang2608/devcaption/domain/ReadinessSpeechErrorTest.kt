package io.github.minhhoang2608.devcaption.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ReadinessSpeechErrorTest {
  private fun error(engine: ActiveSpeechEngine, cause: SpeechUnavailableCause) =
    SpeechUnavailable(engine, cause)

  @Test
  fun deepgramOutOfCredit_marksTheSpeechRow() {
    val rows =
      readinessRows(ReadinessInput())
        .withSpeechError(error(ActiveSpeechEngine.DEEPGRAM, SpeechUnavailableCause.OutOfCredit))
    val speech = rows[1]
    assertFalse(speech.ready)
    assertEquals(ReadinessReason.OUT_OF_CREDIT, speech.reason)
    assertEquals(ReadinessFix.KeyScreen(KeyService.DEEPGRAM), speech.fixTarget)
  }

  @Test
  fun sonioxOutOfCredit_pointsToTheSonioxKey() {
    val rows =
      readinessRows(ReadinessInput(speechSource = SpeechSource.SONIOX))
        .withSpeechError(error(ActiveSpeechEngine.SONIOX, SpeechUnavailableCause.OutOfCredit))
    assertEquals(ReadinessFix.KeyScreen(KeyService.SONIOX), rows[1].fixTarget)
  }

  @Test
  fun otherEngine_otherCauseOrNoError_leaveTheRowsAlone() {
    val base = readinessRows(ReadinessInput())
    assertEquals(
      base,
      base.withSpeechError(error(ActiveSpeechEngine.SONIOX, SpeechUnavailableCause.OutOfCredit)),
    )
    assertEquals(
      base,
      base.withSpeechError(error(ActiveSpeechEngine.DEEPGRAM, SpeechUnavailableCause.NoKey)),
    )
    assertEquals(
      base,
      base.withSpeechError(error(ActiveSpeechEngine.DEEPGRAM, SpeechUnavailableCause.Invalid)),
    )
    assertEquals(base, base.withSpeechError(null))
  }

  @Test
  fun missingKey_keepsItsReason() {
    val rows =
      readinessRows(ReadinessInput(savedKeys = setOf(KeyService.OPENROUTER)))
        .withSpeechError(error(ActiveSpeechEngine.DEEPGRAM, SpeechUnavailableCause.OutOfCredit))
    assertEquals(ReadinessReason.KEY_MISSING, rows[1].reason)
  }
}
