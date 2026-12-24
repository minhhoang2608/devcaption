package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.ConnectionState
import io.github.minhhoang2608.devcaption.domain.FailoverSpeechEngine
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.SpeechEngine
import io.github.minhhoang2608.devcaption.domain.SpeechEvent
import io.github.minhhoang2608.devcaption.domain.SpeechFailureKind
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class E2eSpeechScenarioTest {
  private val audio: Flow<ByteArray> = flow { awaitCancellation() }

  @Test
  fun fromArgParsesKnownValuesAndDefaultsOtherwise() {
    assertEquals(E2eSpeechScenario.DEEPGRAM_QUOTA, E2eSpeechScenario.fromArg("deepgram_quota"))
    assertEquals(
      E2eSpeechScenario.DEEPGRAM_NO_CREDIT,
      E2eSpeechScenario.fromArg("deepgram_no_credit"),
    )
    assertEquals(E2eSpeechScenario.NETWORK_DROP, E2eSpeechScenario.fromArg("network_drop"))
    assertEquals(E2eSpeechScenario.DEFAULT, E2eSpeechScenario.fromArg(null))
    assertEquals(E2eSpeechScenario.DEFAULT, E2eSpeechScenario.fromArg("nonsense"))
  }

  @Test
  fun quotaScenarioFailsWithQuotaKindAfterFirstFinal() {
    val events = E2eSpeechScenario.QUOTA_SCRIPT.map { it.event }
    assertTrue(events.any { it is SpeechEvent.Final })
    assertEquals(SpeechFailureKind.QuotaExhausted, (events.last() as SpeechEvent.Failed).kind)
  }

  @Test
  fun networkDropNeverOpensSoniox() = runTest {
    var sonioxOpened = 0
    val soniox: () -> SpeechEngine = {
      sonioxOpened++
      FakeSpeechEngine(emptyList())
    }
    val engine =
      FailoverSpeechEngine(
        SpeechSource.AUTO,
        E2eSpeechScenario.NETWORK_DROP.deepgramFactory(),
        soniox,
        { it == KeyService.DEEPGRAM || it == KeyService.SONIOX },
      )
    val states = mutableListOf<ConnectionState>()
    val j1 = engine.connection.onEach { states += it }.launchIn(backgroundScope)
    val finals = mutableListOf<SpeechEvent>()
    val j2 = engine.events(audio).onEach { finals += it }.launchIn(backgroundScope)
    advanceTimeBy(4_000)
    runCurrent()
    assertTrue(states.any { it is ConnectionState.Reconnecting })
    advanceTimeBy(25_000)
    runCurrent()
    assertEquals(ConnectionState.Connected, states.last())
    assertEquals(0, sonioxOpened)
    assertFalse(finals.any { it is SpeechEvent.Failed })
    j1.cancel()
    j2.cancel()
  }

  private fun kotlinx.coroutines.test.TestScope.assertHeldOpen(engine: SpeechEngine) {
    var done = false
    val job =
      backgroundScope.launch {
        engine.events(audio).toList()
        done = true
      }
    advanceTimeBy(60_000)
    runCurrent()
    assertFalse(done, "engine completed after its script")
    engine.close()
    runCurrent()
    assertTrue(done, "close() must complete the engine")
    job.cancel()
  }

  @Test
  fun heldOpenEnginesDoNotCompleteAfterScript() = runTest {
    assertHeldOpen(E2eSpeechScenario.DEFAULT.deepgramFactory()())
    assertHeldOpen(E2eSpeechScenario.DEFAULT.sonioxFactory()())
    val drop = E2eSpeechScenario.NETWORK_DROP.deepgramFactory()
    drop()
    assertHeldOpen(drop())
    assertHeldOpen(E2eSpeechScenario.NETWORK_DROP.sonioxFactory()())
  }

  @Test
  fun quotaAndNoCreditStillEndWithFailedEvent() = runTest {
    for (s in listOf(E2eSpeechScenario.DEEPGRAM_QUOTA, E2eSpeechScenario.DEEPGRAM_NO_CREDIT)) {
      val events = s.deepgramFactory()().events(audio).toList()
      val last = events.last() as SpeechEvent.Failed
      assertEquals(SpeechFailureKind.QuotaExhausted, last.kind)
    }
  }
}
