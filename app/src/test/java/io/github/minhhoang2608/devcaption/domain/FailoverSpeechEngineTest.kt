package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FailoverSpeechEngineTest {
  private class Scripted(val script: suspend FlowCollector<SpeechEvent>.() -> Unit) : SpeechEngine {
    var closed = 0

    override fun events(audio: Flow<ByteArray>): Flow<SpeechEvent> = flow { script() }

    override fun close() {
      closed++
    }
  }

  private fun fin(t: String) = SpeechEvent.Final(t, 0)

  private fun failed(kind: SpeechFailureKind) = SpeechEvent.Failed("x", kind)

  private val audio: Flow<ByteArray> = flow { awaitCancellation() }

  private class Factory(val make: (Int) -> Scripted) {
    val created = mutableListOf<Scripted>()
    val count
      get() = created.size

    operator fun invoke(): SpeechEngine = make(created.size).also { created += it }
  }

  private fun deepgramQuota(kind: SpeechFailureKind, finals: Int = 2) = Factory {
    Scripted {
      repeat(finals) { emit(fin("d$it")) }
      emit(failed(kind))
    }
  }

  private val sonioxOk = { Factory { Scripted { emit(fin("s")) } } }

  private fun engine(
    source: SpeechSource,
    dg: Factory,
    sx: Factory,
    keys: Set<KeyService> = setOf(KeyService.DEEPGRAM, KeyService.SONIOX),
  ) = FailoverSpeechEngine(source, dg::invoke, sx::invoke, { it in keys })

  @Test
  fun utteranceEndPassesThroughWithoutSwitching() = runTest {
    val dg = Factory {
      Scripted {
        emit(fin("d"))
        emit(SpeechEvent.UtteranceEnd)
      }
    }
    val sx = sonioxOk()
    val e = engine(SpeechSource.AUTO, dg, sx)
    assertEquals(listOf(fin("d"), SpeechEvent.UtteranceEnd), e.events(audio).toList())
    assertEquals(0, sx.count)
    assertEquals(ActiveSpeechEngine.DEEPGRAM, e.activeEngine.value)
    assertEquals(null, e.speechError.value)
  }

  @Test
  fun switchesToSonioxOnQuotaOrAuthOrRejectedConnect() = runTest {
    for ((kind, finals) in
      listOf(
        SpeechFailureKind.QuotaExhausted to 2,
        SpeechFailureKind.AuthRejected to 2,
        SpeechFailureKind.AuthRejected to 0,
      )) {
      val dg = deepgramQuota(kind, finals)
      val sx = sonioxOk()
      val e = engine(SpeechSource.AUTO, dg, sx)
      val events = e.events(audio).toList()
      assertEquals(finals + 2, events.size)
      assertEquals(SpeechEvent.NewConnection, events[finals])
      assertTrue(events.filter { it !is SpeechEvent.NewConnection }.all { it is SpeechEvent.Final })
      assertEquals(1, sx.count)
      assertEquals(ActiveSpeechEngine.SONIOX, e.activeEngine.value)
      assertEquals(null, e.speechError.value)
    }
  }

  @Test
  fun networkFailuresRetryOnDeepgramWithBackoff() = runTest {
    val times = mutableListOf<Long>()
    val dg = Factory { n ->
      times += currentTime
      Scripted { if (n < 3) emit(failed(SpeechFailureKind.Network)) else emit(fin("ok")) }
    }
    val sx = sonioxOk()
    val e = engine(SpeechSource.AUTO, dg, sx)
    val seen = mutableListOf<ConnectionState>()
    val job = e.events(audio).launchIn(backgroundScope)
    advanceTimeBy(10_000)
    assertEquals(listOf(0L, 1000, 3000, 7000), times)
    assertEquals(0, sx.count)
    assertEquals(ActiveSpeechEngine.DEEPGRAM, e.activeEngine.value)
    assertTrue(seen.isEmpty())
    job.cancel()
  }

  @Test
  fun sonioxNetworkFailureRetriesOnSonioxNeverBackToDeepgram() = runTest {
    val dg = deepgramQuota(SpeechFailureKind.QuotaExhausted)
    val times = mutableListOf<Long>()
    val sx = Factory { n ->
      times += currentTime
      Scripted { if (n == 0) emit(failed(SpeechFailureKind.Network)) else emit(fin("s")) }
    }
    val e = engine(SpeechSource.AUTO, dg, sx)
    val events = e.events(audio).toList()
    assertEquals(listOf(0L, 1000L), times)
    assertEquals(1, dg.count)
    assertEquals(4, events.size) // d0, d1, NewConnection, s
    val e2 = engine(SpeechSource.AUTO, deepgramQuota(SpeechFailureKind.QuotaExhausted), sonioxOk())
    assertEquals(ActiveSpeechEngine.DEEPGRAM, e2.activeEngine.value)
  }

  @Test
  fun sonioxUnusableEndsWithSpeechError() = runTest {
    // Deepgram rejects its key and there is no Soniox key.
    var sx = sonioxOk()
    var e =
      engine(
        SpeechSource.AUTO,
        deepgramQuota(SpeechFailureKind.AuthRejected),
        sx,
        setOf(KeyService.DEEPGRAM),
      )
    var events = e.events(audio).toList()
    assertEquals(
      SpeechUnavailable(ActiveSpeechEngine.SONIOX, SpeechUnavailableCause.NoKey),
      e.speechError.value,
    )
    assertEquals(0, sx.count)
    assertTrue(events.last() is SpeechEvent.Failed)
    // Invalid and out of credit.
    for ((kind, cause) in
      listOf(
        SpeechFailureKind.AuthRejected to SpeechUnavailableCause.Invalid,
        SpeechFailureKind.QuotaExhausted to SpeechUnavailableCause.OutOfCredit,
      )) {
      sx = Factory { Scripted { emit(failed(kind)) } }
      e = engine(SpeechSource.AUTO, deepgramQuota(SpeechFailureKind.AuthRejected), sx)
      events = e.events(audio).toList()
      assertEquals(SpeechUnavailable(ActiveSpeechEngine.SONIOX, cause), e.speechError.value)
      assertTrue(events.last() is SpeechEvent.Failed)
    }
  }

  @Test
  fun outOfCreditWithoutSonioxKeyReportsDeepgramAndTheMissingKey() = runTest {
    for (source in listOf(SpeechSource.AUTO, SpeechSource.DEEPGRAM)) {
      val sx = sonioxOk()
      val dg = deepgramQuota(SpeechFailureKind.QuotaExhausted)
      val e = engine(source, dg, sx, setOf(KeyService.DEEPGRAM))
      val events = e.events(audio).toList()
      assertEquals(
        SpeechUnavailable(
          ActiveSpeechEngine.DEEPGRAM,
          SpeechUnavailableCause.OutOfCredit,
          sonioxKeyMissing = true,
        ),
        e.speechError.value,
      )
      assertEquals(ActiveSpeechEngine.DEEPGRAM, e.activeEngine.value)
      assertEquals(0, sx.count)
      assertEquals(failed(SpeechFailureKind.QuotaExhausted), events.last())
    }
  }

  @Test
  fun autoWithoutDeepgramKeyStartsOnSoniox() = runTest {
    val dg = deepgramQuota(SpeechFailureKind.QuotaExhausted)
    val sx = sonioxOk()
    val e = engine(SpeechSource.AUTO, dg, sx, setOf(KeyService.SONIOX))
    val events = e.events(audio).toList()
    assertTrue(events.all { it is SpeechEvent.Final })
    assertEquals(0, dg.count)
    assertEquals(1, sx.count)
    assertEquals(ActiveSpeechEngine.SONIOX, e.activeEngine.value)
    assertEquals(null, e.speechError.value)
  }

  @Test
  fun autoWithNeitherKeyEndsWithSonioxNoKey() = runTest {
    val dg = deepgramQuota(SpeechFailureKind.QuotaExhausted)
    val sx = sonioxOk()
    val e = engine(SpeechSource.AUTO, dg, sx, emptySet())
    val events = e.events(audio).toList()
    assertTrue(events.last() is SpeechEvent.Failed)
    assertEquals(0, dg.count)
    assertEquals(0, sx.count)
    assertEquals(
      SpeechUnavailable(ActiveSpeechEngine.SONIOX, SpeechUnavailableCause.NoKey),
      e.speechError.value,
    )
  }

  @Test
  fun fixedSourcesNeverSwitch() = runTest {
    val dg = deepgramQuota(SpeechFailureKind.QuotaExhausted)
    val sx = sonioxOk()
    val only = engine(SpeechSource.SONIOX, dg, sx)
    only.events(audio).toList()
    assertEquals(0, dg.count)
    assertEquals(ActiveSpeechEngine.SONIOX, only.activeEngine.value)

    val dg2 = deepgramQuota(SpeechFailureKind.QuotaExhausted)
    val sx2 = sonioxOk()
    val e = engine(SpeechSource.DEEPGRAM, dg2, sx2)
    e.events(audio).toList()
    assertEquals(0, sx2.count)
    assertEquals(
      SpeechUnavailable(ActiveSpeechEngine.DEEPGRAM, SpeechUnavailableCause.OutOfCredit),
      e.speechError.value,
    )
  }

  @Test
  fun cancellingClosesTheActiveEngine() = runTest {
    val dg = Factory {
      Scripted {
        emit(fin("a"))
        awaitCancellation()
      }
    }
    val e = engine(SpeechSource.AUTO, dg, sonioxOk())
    val job = e.events(audio).launchIn(backgroundScope)
    runCurrent()
    job.cancel()
    runCurrent()
    assertTrue(dg.created.single().closed > 0)

    val dg2 = deepgramQuota(SpeechFailureKind.QuotaExhausted)
    val sx = Factory {
      Scripted {
        emit(fin("s"))
        awaitCancellation()
      }
    }
    val e2 = engine(SpeechSource.AUTO, dg2, sx)
    val job2 = e2.events(audio).launchIn(backgroundScope)
    runCurrent()
    assertFalse(sx.created.single().closed > 0)
    job2.cancel()
    runCurrent()
    assertTrue(sx.created.single().closed > 0)
  }

  @Test
  fun emits_new_connection_on_switch_to_soniox() = runTest {
    val e =
      engine(SpeechSource.AUTO, deepgramQuota(SpeechFailureKind.QuotaExhausted, 1), sonioxOk())
    assertEquals(listOf(fin("d0"), SpeechEvent.NewConnection, fin("s")), e.events(audio).toList())
  }

  @Test
  fun no_new_connection_when_staying_on_one_engine() = runTest {
    val e =
      engine(SpeechSource.DEEPGRAM, deepgramQuota(SpeechFailureKind.QuotaExhausted, 1), sonioxOk())
    assertTrue(e.events(audio).toList().none { it == SpeechEvent.NewConnection })
  }
}
