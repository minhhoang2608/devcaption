package io.github.minhhoang2608.devcaption.data.mlkit

import io.github.minhhoang2608.devcaption.data.fake.FakeOfflineTranslator
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.GlossaryEntry
import io.github.minhhoang2608.devcaption.domain.OfflinePackManager
import io.github.minhhoang2608.devcaption.domain.PackState
import io.github.minhhoang2608.devcaption.domain.TranslateError
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MlKitTranslateEngineTest {
  private class StubPack(initial: PackState = PackState.Downloaded) : OfflinePackManager {
    val flow = MutableStateFlow(initial)
    override val state: Flow<PackState> = flow

    override suspend fun download() = Unit

    override suspend fun delete() = Unit
  }

  private val translator = FakeOfflineTranslator()
  private val pack = StubPack()
  private var entries = emptyList<GlossaryEntry>()

  private fun engine(manager: OfflinePackManager = pack, timeout: Long = 10_000) =
    MlKitTranslateEngine(translator, manager, { entries }, timeout)

  @Test
  fun downloadedPack_returnsTranslatorTextWithMlKitOfflineSource() = runTest {
    translator.reply = { "Triển khai thất bại." }
    val r = engine().translate("Deploy failed.", Direction.EN_VI)
    assertEquals("Triển khai thất bại.", r.text)
    assertEquals(TranslationSource.MLKIT, r.source)
    assertEquals("ML Kit · offline", r.source.label)
  }

  @Test
  fun viEnDirection_isPassedToTranslator() = runTest {
    engine().translate("Xin chào", Direction.VI_EN)
    assertEquals(Direction.VI_EN, translator.lastDirection)
  }

  @Test
  fun notDownloaded_throwsOfflinePackMissing_andNeverCallsTranslator() = runTest {
    for (s in
      listOf(
        PackState.NotDownloaded,
        PackState.Downloading(40),
        PackState.WifiRequired,
        PackState.Failed,
      )) {
      try {
        engine(StubPack(s)).translate("Hello", Direction.EN_VI)
        fail("expected OfflinePackMissing for $s")
      } catch (e: TranslateError) {
        assertEquals(TranslateError.OfflinePackMissing, e)
      }
    }
    assertEquals(0, translator.calls)
  }

  @Test
  fun keepEnglishTerm_survivesRoundTripWithOriginalCasing() = runTest {
    entries = listOf(GlossaryEntry(term = "deployment", translation = "", keepEnglish = true))
    translator.reply = { "⟦G0⟧ thất bại" }
    val r = engine().translate("The Deployment failed", Direction.EN_VI)
    assertEquals("The ⟦G0⟧ failed", translator.lastInput)
    assertEquals("Deployment thất bại", r.text)
  }

  @Test
  fun translatedTerm_isRestoredAsTranslation() = runTest {
    entries = listOf(GlossaryEntry(term = "rollback", translation = "hoàn tác"))
    translator.reply = { "Hãy ⟦G0⟧ ngay" }
    val r = engine().translate("Please rollback now", Direction.EN_VI)
    assertEquals("Hãy hoàn tác ngay", r.text)
  }

  @Test
  fun lowercasedPlaceholderFromMlKit_isStillRestored() = runTest {
    entries =
      listOf(
        GlossaryEntry(term = "Kubernetes", translation = "", keepEnglish = true),
        GlossaryEntry(term = "cache", translation = "bộ nhớ đệm"),
      )
    translator.reply = { it.replace("⟦G", "⟦g").replace("Move auth to", "Chuyển auth sang") }
    val r = engine().translate("Move auth to Kubernetes and cache", Direction.EN_VI)
    assertEquals("Chuyển auth sang Kubernetes and bộ nhớ đệm", r.text)
  }

  @Test
  fun droppedPlaceholder_keepsRemainingText() = runTest {
    entries = listOf(GlossaryEntry(term = "rollback", translation = "hoàn tác"))
    translator.reply = { "Hãy ngay" }
    assertEquals("Hãy ngay", engine().translate("Please rollback now", Direction.EN_VI).text)
  }

  @Test
  fun glossaryReadPerCall() = runTest {
    val e = engine()
    e.translate("rollback", Direction.EN_VI)
    assertEquals("rollback", translator.lastInput)
    entries = listOf(GlossaryEntry(term = "rollback", translation = "hoàn tác"))
    e.translate("rollback", Direction.EN_VI)
    assertEquals("⟦G0⟧", translator.lastInput)
  }

  @Test
  fun hangingTranslator_failsWithTimeoutAfter10s() = runTest {
    translator.hang = true
    val job =
      async(start = CoroutineStart.UNDISPATCHED) {
        runCatching { engine().translate("Hello", Direction.EN_VI) }
      }
    advanceTimeBy(9_999)
    runCurrent()
    assertFalse(job.isCompleted)
    advanceTimeBy(1)
    runCurrent()
    assertEquals(TranslateError.Timeout, job.await().exceptionOrNull())
    assertEquals(10_000, currentTime)
  }

  @Test
  fun hangingPackState_alsoTimesOut() = runTest {
    val hanging =
      object : OfflinePackManager {
        override val state: Flow<PackState> = flow { awaitCancellation() }

        override suspend fun download() = Unit

        override suspend fun delete() = Unit
      }
    val job = async { runCatching { engine(hanging).translate("Hello", Direction.EN_VI) } }
    advanceTimeBy(10_001)
    runCurrent()
    assertEquals(TranslateError.Timeout, job.await().exceptionOrNull())
    assertEquals(0, translator.calls)
  }

  @Test
  fun callerCancellation_isPropagated() = runTest {
    translator.hang = true
    val job = async { engine().translate("Hello", Direction.EN_VI) }
    runCurrent()
    job.cancel()
    try {
      job.await()
      fail("expected cancellation")
    } catch (e: CancellationException) {
      assertFalse(e is TranslateError)
    }
  }

  @Test
  fun translatorException_becomesTypedErrorWithoutInputText() = runTest {
    translator.failure = IllegalStateException("boom secret-input")
    try {
      engine().translate("secret-input", Direction.EN_VI)
      fail("expected TranslateError")
    } catch (e: TranslateError) {
      assertEquals(TranslateError.EmptyResponse, e)
      assertFalse(e.toString().contains("secret-input"))
    }
  }

  @Test
  fun modelMissingMessage_mapsToOfflinePackMissing() = runTest {
    translator.failure = RuntimeException("Model not downloaded yet")
    try {
      engine().translate("Hello", Direction.EN_VI)
      fail("expected TranslateError")
    } catch (e: TranslateError) {
      assertEquals(TranslateError.OfflinePackMissing, e)
    }
  }

  @Test
  fun blankResult_throwsEmptyResponse() = runTest {
    translator.reply = { "  " }
    try {
      engine().translate("Hello", Direction.EN_VI)
      fail("expected EmptyResponse")
    } catch (e: TranslateError) {
      assertTrue(e == TranslateError.EmptyResponse)
    }
  }
}
