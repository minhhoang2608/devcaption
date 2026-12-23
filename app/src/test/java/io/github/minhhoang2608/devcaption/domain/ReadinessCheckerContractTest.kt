package io.github.minhhoang2608.devcaption.domain

import app.cash.turbine.test
import io.github.minhhoang2608.devcaption.data.fake.FakeReadinessChecker
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory

/** One contract, run against the real checker (over in-memory readers) and the Fake. */
class ReadinessCheckerContractTest {
  private val now = Instant.parse("2026-12-23T10:00:00Z")

  private class World(var micGranted: Boolean) {
    val settings = FakeSettingsRepository()
    val keys = InMemoryKeyStore()
    val usage = FakeUsageCounter(dailyCap = 2)
  }

  private fun real(w: World) =
    RealReadinessChecker(
      { w.micGranted },
      w.keys,
      w.settings,
      w.usage,
      Clock.fixed(now, ZoneOffset.UTC),
    )

  private suspend fun real(input: ReadinessInput): ReadinessChecker {
    val w = World(input.micGranted)
    w.settings.setSpeechSource(input.speechSource)
    input.savedKeys.forEach { w.keys.save(it, "dummy-value") }
    repeat(w.usage.dailyCap - input.remainingCalls) { w.usage.record(now) }
    return real(w)
  }

  private val keySets: List<Set<KeyService>> =
    KeyService.entries.fold(listOf(emptySet())) { sets, k -> sets + sets.map { it + k } }

  private val inputs: List<ReadinessInput> =
    listOf(true, false).flatMap { mic ->
      SpeechSource.entries.flatMap { source ->
        keySets.flatMap { keys ->
          listOf(0, 1, 2).map { left -> ReadinessInput(mic, source, keys, left) }
        }
      }
    }

  /** The expected rows, written out separately from the rule under test. */
  private fun expected(i: ReadinessInput): List<ReadinessRow> {
    val speech =
      when (i.speechSource) {
        SpeechSource.AUTO,
        SpeechSource.DEEPGRAM -> KeyService.DEEPGRAM
        SpeechSource.SONIOX -> KeyService.SONIOX
      }
    val mic =
      if (i.micGranted) ReadinessRow(ReadinessKind.MIC, true, null, null, null)
      else
        ReadinessRow(
          ReadinessKind.MIC,
          false,
          ReadinessReason.MIC_PERMISSION_MISSING,
          ReadinessFix.MicPermission,
          null,
        )
    val speechRow =
      if (speech in i.savedKeys) ReadinessRow(ReadinessKind.SPEECH, true, null, null, speech)
      else
        ReadinessRow(
          ReadinessKind.SPEECH,
          false,
          ReadinessReason.KEY_MISSING,
          ReadinessFix.KeyScreen(speech),
          speech,
        )
    val or = KeyService.OPENROUTER
    val translateReason =
      if (or !in i.savedKeys) ReadinessReason.KEY_MISSING
      else if (i.remainingCalls == 0) ReadinessReason.DAILY_CAP_REACHED else null
    val translate =
      if (translateReason == null) ReadinessRow(ReadinessKind.TRANSLATE, true, null, null, or)
      else
        ReadinessRow(
          ReadinessKind.TRANSLATE,
          false,
          translateReason,
          ReadinessFix.KeyScreen(or),
          or,
        )
    return listOf(mic, speechRow, translate)
  }

  @TestFactory
  fun everyCombination(): List<DynamicTest> =
    inputs.flatMap { input ->
      listOf(
        dynamicTest("real $input") {
          runTest { assertEquals(expected(input), real(input).rows.first()) }
        },
        dynamicTest("fake $input") {
          runTest { assertEquals(expected(input), FakeReadinessChecker(input).rows.first()) }
        },
      )
    }

  @Test
  fun speechRowIsDeepgramAndSonioxOnlyWhenChosen() = runTest {
    suspend fun speech(source: SpeechSource) =
      real(ReadinessInput(speechSource = source, remainingCalls = 2))
        .rows
        .first()
        .single { it.kind == ReadinessKind.SPEECH }
        .service
    assertEquals(KeyService.DEEPGRAM, speech(SpeechSource.AUTO))
    assertEquals(KeyService.DEEPGRAM, speech(SpeechSource.DEEPGRAM))
    assertEquals(KeyService.SONIOX, speech(SpeechSource.SONIOX))
  }

  @Test
  fun realFollowsSettingsAndRereadsTheRestOnRefresh() = runTest {
    val w = World(micGranted = false)
    val checker = real(w)
    checker.rows.test {
      assertEquals(listOf(false, false, false), awaitItem().map { it.ready })
      w.settings.setSpeechSource(SpeechSource.SONIOX)
      assertEquals(KeyService.SONIOX, awaitItem()[1].service)

      w.micGranted = true
      w.keys.save(KeyService.SONIOX, "dummy-value")
      w.keys.save(KeyService.OPENROUTER, "dummy-value")
      expectNoEvents()
      checker.refresh()
      assertEquals(listOf(true, true, true), awaitItem().map { it.ready })

      repeat(2) { w.usage.record(now) }
      checker.refresh()
      assertEquals(ReadinessReason.DAILY_CAP_REACHED, awaitItem()[2].reason)
      checker.refresh()
      expectNoEvents()
    }
  }

  @Test
  fun fakeShowsANewInputOnRefresh() = runTest {
    val fake = FakeReadinessChecker()
    fake.rows.test {
      assertEquals(listOf(true, true, true), awaitItem().map { it.ready })
      fake.input = ReadinessInput(micGranted = false)
      expectNoEvents()
      fake.refresh()
      assertEquals(ReadinessReason.MIC_PERMISSION_MISSING, awaitItem()[0].reason)
      assertEquals(1, fake.refreshCount)
    }
  }
}
