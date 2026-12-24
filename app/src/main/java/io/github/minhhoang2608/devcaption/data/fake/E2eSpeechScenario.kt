package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.data.fake.FakeSpeechEngine.Step
import io.github.minhhoang2608.devcaption.domain.SpeechEngine
import io.github.minhhoang2608.devcaption.domain.SpeechEvent
import io.github.minhhoang2608.devcaption.domain.SpeechFailureKind

/**
 * Scripted speech behaviour of the E2E build, chosen by the `e2e_speech_scenario` launch argument.
 * Fake only: nothing here opens a network connection.
 */
enum class E2eSpeechScenario {
  /** The normal scripted conversation. */
  DEFAULT,

  /** Deepgram runs out of credit after the first final caption; Soniox continues. */
  DEEPGRAM_QUOTA,

  /** Deepgram has no credit from the start, so it makes no caption; Soniox continues. */
  DEEPGRAM_NO_CREDIT,

  /** Deepgram drops once; the reconnect stays silent for a while. Soniox is never used. */
  NETWORK_DROP;

  /** A factory for the Deepgram side. The engine counter lives in the returned lambda. */
  fun deepgramFactory(): () -> SpeechEngine =
    when (this) {
      DEFAULT -> ({ FakeSpeechEngine(holdOpen = true) })
      DEEPGRAM_QUOTA -> ({ FakeSpeechEngine(QUOTA_SCRIPT) })
      DEEPGRAM_NO_CREDIT -> ({ FakeSpeechEngine(NO_CREDIT_SCRIPT) })
      NETWORK_DROP -> {
        var n = 0
        ({
          if (n++ == 0) FakeSpeechEngine(DROP_SCRIPT)
          else FakeSpeechEngine(RECONNECT_SCRIPT, holdOpen = true)
        })
      }
    }

  /** A factory for the Soniox side. */
  fun sonioxFactory(): () -> SpeechEngine =
    when (this) {
      DEFAULT,
      DEEPGRAM_QUOTA,
      DEEPGRAM_NO_CREDIT -> ({ FakeSpeechEngine(SONIOX_SCRIPT, holdOpen = true) })
      NETWORK_DROP -> ({ FakeSpeechEngine(SONIOX_SCRIPT, holdOpen = true) })
    }

  companion object {
    fun fromArg(value: String?): E2eSpeechScenario =
      entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: DEFAULT

    private val FIRST_FINAL = SpeechEvent.Final("Can we move the release to Thursday?", 0)

    private val NO_CREDIT =
      SpeechEvent.Failed("Deepgram: no credit left", SpeechFailureKind.QuotaExhausted)

    val QUOTA_SCRIPT =
      listOf(
        Step(1000, SpeechEvent.Interim("Can we move the release")),
        Step(1000, FIRST_FINAL),
        Step(3000, NO_CREDIT),
      )

    val NO_CREDIT_SCRIPT = listOf(Step(500, NO_CREDIT))

    val SONIOX_SCRIPT = listOf(Step(500, SpeechEvent.Final("Sure, Thursday works for me.", 1)))

    val DROP_SCRIPT =
      listOf(
        Step(1000, FIRST_FINAL),
        Step(2000, SpeechEvent.Failed("network", SpeechFailureKind.Network)),
      )

    /** Silent long enough for a flow to see the reconnect bar, then it recovers. */
    val RECONNECT_SCRIPT =
      listOf(Step(20_000, SpeechEvent.Final("Sure, Thursday works for me.", 1)))
  }
}
