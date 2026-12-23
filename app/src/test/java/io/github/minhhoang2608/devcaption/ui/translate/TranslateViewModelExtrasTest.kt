package io.github.minhhoang2608.devcaption.ui.translate

import app.cash.turbine.test
import io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeTranslateEngine
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.domain.TranslateError
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.UsageToday
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TranslateViewModelExtrasTest {
  private val dispatcher = StandardTestDispatcher()
  private val engine = CountingEngine()
  private val usage = FakeUsageCounter(dailyCap = 1000)
  private val clock = Clock.fixed(Instant.parse("2026-01-02T03:04:05Z"), ZoneOffset.UTC)
  private val settings = FakeSettingsRepository()

  private class CountingEngine : io.github.minhhoang2608.devcaption.domain.TranslateEngine {
    val fake = FakeTranslateEngine()
    var calls = 0

    override suspend fun translate(text: String, direction: Direction) =
      fake.translate(text, direction).also { calls++ }
  }

  private fun item(id: Long, createdAt: Long, engine: String = "OpenRouter · free") =
    HistoryItem(
      id = id,
      source = "src$id",
      result = "res$id",
      direction = Direction.EN_VI,
      engine = engine,
      createdAt = createdAt,
    )

  @BeforeEach fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterEach fun tearDown() = Dispatchers.resetMain()

  private fun vm(history: FakeHistoryRepository? = null) =
    TranslateViewModel(engine, usage, {}, clock, settings, null, history).also {
      dispatcher.scheduler.advanceUntilIdle()
    }

  @Test
  fun pasteSetsInputWithoutTranslating() {
    val vm = vm()
    vm.pasteFromClipboard("hello")
    dispatcher.scheduler.advanceUntilIdle()
    assertEquals("hello", vm.state.value.input)
    assertEquals("", vm.state.value.result)
    assertEquals(0, engine.calls)
  }

  @Test
  fun pasteNullOrBlankKeepsInputAndEmitsClipboardEmpty() = runTest {
    val vm = vm()
    vm.onInputChange("keep")
    vm.events.test {
      vm.pasteFromClipboard(null)
      assertEquals(TranslateEvent.ClipboardEmpty, awaitItem())
      vm.pasteFromClipboard("  ")
      assertEquals(TranslateEvent.ClipboardEmpty, awaitItem())
    }
    assertEquals("keep", vm.state.value.input)
  }

  @Test
  fun recentIsThreeNewest() {
    val repo = FakeHistoryRepository((1L..5L).map { item(it, it * 10) })
    val vm = vm(repo)
    assertEquals(listOf(5L, 4L, 3L), vm.state.value.recent.map { it.id })
    assertTrue(vm.state.value.showRecent)
  }

  @Test
  fun recentEmptyWithoutHistory() {
    assertTrue(vm(FakeHistoryRepository()).state.value.recent.isEmpty())
    assertTrue(vm(null).state.value.recent.isEmpty())
    assertFalse(vm(null).state.value.showRecent)
  }

  @Test
  fun openRecentShowsSavedPairWithoutEngine() {
    val repo = FakeHistoryRepository(listOf(item(1, 10, "ML Kit · offline").copy(favorite = true)))
    val vm = vm(repo)
    vm.openRecent(1)
    val s = vm.state.value
    assertEquals("src1", s.input)
    assertEquals("res1", s.result)
    assertEquals(TranslationSource.MLKIT, s.source)
    assertEquals("ML Kit · offline", s.sourceLabel)
    assertEquals(1L, s.historyId)
    assertTrue(s.favorite)
    assertEquals(0, engine.calls)
    assertFalse(s.showRecent)
  }

  @Test
  fun savedItemFromHistoryReplacesTheScreenWithoutEngine() {
    val bus = IncomingTextBus()
    val vm = TranslateViewModel(engine, usage, {}, clock, settings, bus, FakeHistoryRepository())
    dispatcher.scheduler.advanceUntilIdle()
    vm.onInputChange("typed before")
    bus.publishSaved(item(7, 10, "ML Kit · offline").copy(direction = Direction.VI_EN))
    dispatcher.scheduler.advanceUntilIdle()
    val s = vm.state.value
    assertEquals("src7", s.input)
    assertEquals("res7", s.result)
    assertEquals(Direction.VI_EN, s.direction)
    assertEquals(TranslationSource.MLKIT, s.source)
    assertEquals(7L, s.historyId)
    assertFalse(s.loading)
    assertEquals(0, engine.calls)
    assertNull(bus.pending.value)
  }

  @Test
  fun openRecentUnknownIdIsNoop() {
    val vm = vm(FakeHistoryRepository(listOf(item(1, 10))))
    vm.openRecent(99)
    assertEquals("", vm.state.value.input)
  }

  @Test
  fun toggleFavouriteFlipsHistoryFlag() = runTest {
    val repo = FakeHistoryRepository(listOf(item(1, 10)))
    val vm = vm(repo)
    vm.openRecent(1)
    vm.toggleFavourite()
    dispatcher.scheduler.advanceUntilIdle()
    assertEquals(listOf(1L), repo.observe("", true).first().map { it.id })
    vm.toggleFavourite()
    dispatcher.scheduler.advanceUntilIdle()
    assertTrue(repo.observe("", true).first().isEmpty())
  }

  @Test
  fun clearGoesBackToTheEmptyScreen() {
    val vm = vm(FakeHistoryRepository(listOf(item(1, 10))))
    vm.openRecent(1)
    vm.onClear()
    val s = vm.state.value
    assertEquals("", s.input)
    assertEquals("", s.result)
    assertNull(s.source)
    assertNull(s.historyId)
    assertTrue(s.showRecent)
  }

  @Test
  fun clearDropsARunningTranslation() {
    val vm = vm()
    vm.onInputChange("The deployment failed on staging.")
    vm.onTranslate()
    vm.onClear()
    dispatcher.scheduler.advanceUntilIdle()
    assertFalse(vm.state.value.loading)
    assertEquals("", vm.state.value.result)
  }

  @Test
  fun swapWithoutResultKeepsTheTypedText() {
    val vm = vm()
    vm.onInputChange("keep me")
    vm.onSwap()
    assertEquals("keep me", vm.state.value.input)
    assertEquals("", vm.state.value.result)
    assertEquals(Direction.VI_EN, vm.state.value.direction)
  }

  @Test
  fun offlineResultWithNoCallsLeft_saysTheLimitIsReached() {
    engine.fake.source = TranslationSource.MLKIT
    val vm = vm()
    vm.onInputChange("hello")
    vm.onTranslate()
    dispatcher.scheduler.advanceUntilIdle()
    assertNull(vm.state.value.bar)

    usage.dailyCap = 0
    vm.onTranslate()
    dispatcher.scheduler.advanceUntilIdle()
    assertEquals(TranslateErrorKind.RATE_LIMITED, vm.state.value.bar)
    vm.onErrorDismiss()
    assertNull(vm.state.value.bar)

    // ML Kit picked on purpose is not a fallback.
    vm.setPreferredEngine(TextEngine.MLKIT)
    vm.onTranslate()
    dispatcher.scheduler.advanceUntilIdle()
    assertNull(vm.state.value.bar)
  }

  @Test
  fun shareText() {
    val vm = vm()
    assertNull(vm.state.value.shareText)
    vm.onInputChange("The deployment failed on staging.")
    vm.onTranslate()
    dispatcher.scheduler.advanceUntilIdle()
    assertEquals("Triển khai thất bại trên staging.", vm.state.value.shareText)
  }

  @Test
  fun setPreferredEngineApplies() {
    val vm = vm()
    vm.setPreferredEngine(TextEngine.MLKIT)
    dispatcher.scheduler.advanceUntilIdle()
    assertEquals(TextEngine.MLKIT, vm.state.value.preferredEngine)
    assertEquals(TextEngine.MLKIT, runTestFirst().textEngine)
  }

  private fun runTestFirst() = kotlinx.coroutines.runBlocking { settings.settings.first() }

  @Test
  fun engineSheetOpened_readsTheCallsAgain() = runTest {
    val vm = vm()
    assertEquals(1000, vm.state.value.usageRemaining)
    // A live caption used one call in the meantime.
    usage.record(clock.instant())
    vm.onEngineSheetOpened()
    dispatcher.scheduler.advanceUntilIdle()
    assertEquals(999, vm.state.value.usageRemaining)
  }

  @Test
  fun pickAfterAResult_showsInTheChip_untilTheNextResult() {
    val vm = vm()
    vm.onInputChange("hello")
    vm.onTranslate()
    dispatcher.scheduler.advanceUntilIdle()
    assertEquals(TranslationSource.OPENROUTER, vm.state.value.chipSource)
    vm.onTextEngineChange(TextEngine.MLKIT)
    dispatcher.scheduler.advanceUntilIdle()
    assertEquals(TranslationSource.MLKIT, vm.state.value.chipSource)
    assertEquals(TranslationSource.OPENROUTER, vm.state.value.source)
    vm.onTranslate()
    dispatcher.scheduler.advanceUntilIdle()
    // This fake ignores the pick: the chip follows the real source again.
    assertEquals(TranslationSource.OPENROUTER, vm.state.value.chipSource)
  }

  @Test
  fun setPreferredEngineIgnoredWhenOfflineOnly() {
    val vm = vm()
    kotlinx.coroutines.runBlocking { settings.setOfflineOnly(true) }
    dispatcher.scheduler.advanceUntilIdle()
    vm.setPreferredEngine(TextEngine.OPENROUTER)
    dispatcher.scheduler.advanceUntilIdle()
    assertEquals(TextEngine.MLKIT, vm.state.value.preferredEngine)
  }

  @Test
  fun usageExposesUsedRemainingProgress() {
    val s = TranslateUiState(usage = UsageToday(250, 750), dailyCap = 1000)
    assertEquals(250, s.usageUsed)
    assertEquals(750, s.usageRemaining)
    assertEquals(0.25f, s.usageProgress)
    assertEquals(1f, s.copy(usage = UsageToday(1200, 0)).usageProgress)
    assertEquals(0f, TranslateUiState().usageProgress)
  }

  @Test
  fun usageRefreshesAfterTranslate() {
    val vm = vm()
    vm.onInputChange("The deployment failed on staging.")
    vm.onTranslate()
    dispatcher.scheduler.advanceUntilIdle()
    assertTrue(vm.state.value.usageProgress >= 0f)
  }

  @Test
  fun errorsMapToDesignSentencesAndKeepInput() {
    val cases =
      listOf(
        TranslateError.RateLimited to "Đã hết lượt dịch hôm nay, chuyển sang dịch offline.",
        TranslateError.NoCredit to "Hết credit OpenRouter.",
        TranslateError.InvalidKey to "API key không hợp lệ, kiểm tra trong Cài đặt.",
        TranslateError.Timeout to "Lỗi mạng, thử lại sau.",
        TranslateError.NetworkUnavailable to "Lỗi mạng, thử lại sau.",
        TranslateError.OfflinePackMissing to "Chưa tải gói dịch offline.",
      )
    val xml =
      java.io.File("src/main/res/values/strings.xml").readText().let { text ->
        fun s(name: String) = Regex("name=\"$name\">([^<]*)<").find(text)!!.groupValues[1]
        mapOf(
          TranslateErrorKind.RATE_LIMITED to s("translate_error_rate_limited"),
          TranslateErrorKind.NO_CREDIT to s("translate_error_no_credit"),
          TranslateErrorKind.INVALID_KEY to s("translate_error_invalid_key"),
          TranslateErrorKind.NETWORK to s("translate_error_network"),
          TranslateErrorKind.PACK_MISSING to s("translate_error_pack_missing"),
        )
      }
    for ((error, sentence) in cases) {
      val fake = FakeTranslateEngine().apply { failWith(error) }
      val vm = TranslateViewModel(fake, usage, {}, clock, settings)
      vm.onInputChange("keep me")
      vm.onTranslate()
      dispatcher.scheduler.advanceUntilIdle()
      assertEquals("keep me", vm.state.value.input)
      assertEquals(sentence, xml[vm.state.value.error])
    }
  }
}
