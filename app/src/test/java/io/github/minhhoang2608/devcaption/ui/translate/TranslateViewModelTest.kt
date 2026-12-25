package io.github.minhhoang2608.devcaption.ui.translate

import app.cash.turbine.test
import io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeTranslateEngine
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.HistoryRecordingTranslateEngine
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.domain.TranslateError
import io.github.minhhoang2608.devcaption.domain.TranslateResult
import io.github.minhhoang2608.devcaption.domain.TranslateWarning
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource

@OptIn(ExperimentalCoroutinesApi::class)
class TranslateViewModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val engine = FakeTranslateEngine()
  private val usage = FakeUsageCounter(dailyCap = 1000)
  private val copied = mutableListOf<String>()
  private val clock = Clock.fixed(Instant.parse("2026-01-02T03:04:05Z"), ZoneOffset.UTC)
  private val settings = FakeSettingsRepository()
  private lateinit var vm: TranslateViewModel

  @BeforeEach
  fun setUp() {
    Dispatchers.setMain(dispatcher)
    vm = TranslateViewModel(engine, usage, { copied += it }, clock, settings)
  }

  @AfterEach
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun translate(text: String) {
    vm.onInputChange(text)
    vm.onTranslate()
    dispatcher.scheduler.advanceUntilIdle()
  }

  @Test
  fun englishInput_translatesToVietnamese() {
    translate("The deployment failed on staging.")
    assertEquals("Triển khai thất bại trên staging.", vm.state.value.result)
    assertEquals(Direction.EN_VI, vm.state.value.direction)
  }

  @Test
  fun vietnameseInput_translatesToEnglish() {
    translate("Bản build bị lỗi.")
    assertEquals("The build failed.", vm.state.value.result)
    assertEquals(Direction.VI_EN, vm.state.value.direction)
  }

  @Test
  fun swap_flipsDirectionAndSwapsContents() {
    translate("The deployment failed on staging.")
    vm.onSwap()
    val s = vm.state.value
    assertEquals(Direction.VI_EN, s.direction)
    assertEquals("Triển khai thất bại trên staging.", s.input)
    assertEquals("The deployment failed on staging.", s.result)
    assertNull(s.source)
  }

  @Test
  fun copy_putsResultOnClipboardAndEmitsCopied() = runTest {
    translate("The deployment failed on staging.")
    vm.events.test {
      vm.onCopy()
      assertEquals(TranslateEvent.Copied, awaitItem())
    }
    assertEquals(listOf("Triển khai thất bại trên staging."), copied)
  }

  @Test
  fun sourceLabel_followsResult() {
    translate("The deployment failed on staging.")
    assertEquals("OpenRouter · free", vm.state.value.source?.label)
    engine.source = TranslationSource.MLKIT
    translate("The deployment failed on staging.")
    assertEquals("ML Kit · offline", vm.state.value.source?.label)
  }

  @Test
  fun usageBar_showsCountAndRemaining() {
    repeat(3) { kotlinx.coroutines.runBlocking { usage.record(clock.instant()) } }
    vm = TranslateViewModel(engine, usage, { copied += it }, clock, settings)
    dispatcher.scheduler.advanceUntilIdle()
    assertEquals(3, vm.state.value.usage?.calls)
    assertEquals(997, vm.state.value.usage?.remaining)
  }

  @Test
  fun usage_updatesAfterSuccessfulTranslation() {
    repeat(3) { kotlinx.coroutines.runBlocking { usage.record(clock.instant()) } }
    // The engine chain records real calls; the view model only refreshes the bar afterwards.
    val recording =
      object : io.github.minhhoang2608.devcaption.domain.TranslateEngine {
        override suspend fun translate(
          text: String,
          direction: io.github.minhhoang2608.devcaption.domain.Direction,
        ): TranslateResult {
          usage.record(clock.instant())
          return engine.translate(text, direction)
        }
      }
    vm = TranslateViewModel(recording, usage, { copied += it }, clock, settings)
    translate("The deployment failed on staging.")
    assertEquals(4, vm.state.value.usage?.calls)
    assertEquals(996, vm.state.value.usage?.remaining)
  }

  @Test
  fun offlineResult_viewModelDoesNotCountItself() {
    engine.source = TranslationSource.MLKIT
    translate("The deployment failed on staging.")
    assertEquals(0, vm.state.value.usage?.calls)
    val today = kotlinx.coroutines.runBlocking { usage.lastDays(clock.instant(), 1) }.single()
    // The fallback engine owns usage counting; the view model must not double count.
    assertEquals(0, today.offlineCalls)
    assertEquals(0, today.llmCalls)
  }

  @Test
  fun emptyInput_disablesTranslate() {
    assertFalse(vm.state.value.canTranslate)
    vm.onInputChange("   \n")
    assertFalse(vm.state.value.canTranslate)
    vm.onTranslate()
    dispatcher.scheduler.advanceUntilIdle()
    assertEquals("", vm.state.value.result)
  }

  @ParameterizedTest
  @MethodSource("errors")
  fun engineError_showsMessageAndKeepsInput(error: TranslateError, kind: TranslateErrorKind) {
    engine.failWith(error)
    translate("The deployment failed on staging.")
    assertEquals(kind, vm.state.value.error)
    assertEquals("The deployment failed on staging.", vm.state.value.input)
    assertFalse(vm.state.value.loading)
  }

  @Test
  fun packMissing_offersSettingsAndEmitsEvent() = runTest {
    engine.failWith(TranslateError.OfflinePackMissing)
    translate("The deployment failed on staging.")
    assertTrue(vm.state.value.showSettingsAction)
    vm.events.test {
      vm.onOpenSettings()
      assertEquals(TranslateEvent.OpenSettings, awaitItem())
    }
  }

  @Test
  fun networkError_keepsTranslateUsableAndRecovers() {
    engine.failWith(TranslateError.NetworkUnavailable)
    translate("The deployment failed on staging.")
    assertEquals(TranslateErrorKind.NETWORK, vm.state.value.error)
    assertFalse(vm.state.value.showSettingsAction)
    assertTrue(vm.state.value.canTranslate)
    vm.onErrorDismiss()
    assertNull(vm.state.value.error)
    engine.failWith(TranslateError.NetworkUnavailable)
    vm.onTranslate()
    dispatcher.scheduler.advanceUntilIdle()
    engine.failWith(null)
    vm.onTranslate()
    dispatcher.scheduler.advanceUntilIdle()
    assertNull(vm.state.value.error)
    assertEquals("Triển khai thất bại trên staging.", vm.state.value.result)
  }

  @Test
  fun error_keepsPreviousResult() {
    translate("The deployment failed on staging.")
    engine.failWith(TranslateError.Timeout)
    vm.onTranslate()
    dispatcher.scheduler.advanceUntilIdle()
    assertEquals("Triển khai thất bại trên staging.", vm.state.value.result)
  }

  @Test
  fun noModelAvailableWarning_isExposed() {
    engine.warning = TranslateWarning.NoModelAvailable
    translate("The deployment failed on staging.")
    assertEquals(TranslateWarning.NoModelAvailable, vm.state.value.warning)
  }

  @Test
  fun warning_isExposedAndClearedOnNextSuccess() {
    engine.warning = TranslateWarning.InvalidKey
    translate("The deployment failed on staging.")
    assertEquals(TranslateWarning.InvalidKey, vm.state.value.warning)
    engine.warning = null
    vm.onTranslate()
    dispatcher.scheduler.advanceUntilIdle()
    assertNull(vm.state.value.warning)
  }

  @Test
  fun loading_trueWhileTranslating() {
    vm.onInputChange("The deployment failed on staging.")
    vm.onTranslate()
    assertTrue(vm.state.value.loading)
    assertFalse(vm.state.value.canTranslate)
    dispatcher.scheduler.advanceUntilIdle()
    assertFalse(vm.state.value.loading)
  }

  companion object {
    @JvmStatic
    fun errors() =
      listOf(
        Arguments.of(TranslateError.RateLimited, TranslateErrorKind.RATE_LIMITED),
        Arguments.of(TranslateError.NoCredit, TranslateErrorKind.NO_CREDIT),
        Arguments.of(TranslateError.InvalidKey, TranslateErrorKind.INVALID_KEY),
        Arguments.of(TranslateError.Timeout, TranslateErrorKind.NETWORK),
        Arguments.of(TranslateError.NetworkUnavailable, TranslateErrorKind.NETWORK),
        Arguments.of(TranslateError.EmptyResponse, TranslateErrorKind.NETWORK),
        Arguments.of(TranslateError.ServerError(503), TranslateErrorKind.NETWORK),
        Arguments.of(TranslateError.OfflinePackMissing, TranslateErrorKind.PACK_MISSING),
      )
  }

  @Test
  fun onIncomingText_autoTranslate_setsInputAndShowsEngineResultAndSource() {
    vm.onIncomingText("The deployment failed on staging.", autoTranslate = true)
    dispatcher.scheduler.advanceUntilIdle()
    val st = vm.state.value
    assertEquals("The deployment failed on staging.", st.input)
    assertEquals("Triển khai thất bại trên staging.", st.result)
    assertEquals(TranslationSource.OPENROUTER, st.source)
  }

  @Test
  fun onIncomingText_replacesPreviousInputAndResult() {
    translate("The deployment failed on staging.")
    vm.onIncomingText("Bản build bị lỗi.", autoTranslate = false)
    val st = vm.state.value
    assertEquals("Bản build bị lỗi.", st.input)
    assertEquals("", st.result)
    assertNull(st.source)
  }

  @Test
  fun onIncomingText_whileLoading_cancelsOldJob() {
    vm.onInputChange("The deployment failed on staging.")
    vm.onTranslate()
    vm.onIncomingText("Bản build bị lỗi.", autoTranslate = true)
    dispatcher.scheduler.advanceUntilIdle()
    assertEquals("The build failed.", vm.state.value.result)
    assertFalse(vm.state.value.loading)
  }

  @Test
  fun onIncomingText_withPreset_showsPresetWithoutCallingEngine() {
    val calls = mutableListOf<String>()
    val counting =
      object : io.github.minhhoang2608.devcaption.domain.TranslateEngine {
        override suspend fun translate(
          text: String,
          direction: Direction,
        ): io.github.minhhoang2608.devcaption.domain.TranslateResult {
          calls += text
          return engine.translate(text, direction)
        }
      }
    vm = TranslateViewModel(counting, usage, { copied += it }, clock, settings)
    val preset =
      io.github.minhhoang2608.devcaption.domain.TranslateResult("Xin chào", TranslationSource.MLKIT)
    vm.onIncomingText("Hello", autoTranslate = true, presetResult = preset)
    dispatcher.scheduler.advanceUntilIdle()
    assertTrue(calls.isEmpty())
    assertEquals("Xin chào", vm.state.value.result)
    assertEquals(TranslationSource.MLKIT, vm.state.value.source)
    assertFalse(vm.state.value.loading)
  }

  @Test
  fun onIncomingText_noAutoNoPreset_onlyFillsInput() {
    vm.onIncomingText("Hello", autoTranslate = false)
    dispatcher.scheduler.advanceUntilIdle()
    assertEquals("Hello", vm.state.value.input)
    assertEquals("", vm.state.value.result)
  }

  @Test
  fun bus_publishedBeforeViewModelCreated_isDeliveredAndConsumed() {
    val bus = IncomingTextBus()
    bus.publish("The deployment failed on staging.", true)
    vm = TranslateViewModel(engine, usage, { copied += it }, clock, settings, bus)
    dispatcher.scheduler.advanceUntilIdle()
    assertEquals("Triển khai thất bại trên staging.", vm.state.value.result)
    assertNull(bus.pending.value)
  }

  @Test
  fun bus_publishWithAutoTranslate_translatesOnceWithTwoCollectors() {
    val calls = mutableListOf<String>()
    val counting =
      object : io.github.minhhoang2608.devcaption.domain.TranslateEngine {
        override suspend fun translate(
          text: String,
          direction: Direction,
        ): io.github.minhhoang2608.devcaption.domain.TranslateResult {
          calls += text
          return engine.translate(text, direction)
        }
      }
    val bus = IncomingTextBus()
    vm = TranslateViewModel(counting, usage, { copied += it }, clock, settings, bus)
    // The shell collects the switch signal alongside the view model; neither may cause a retry.
    val signals = mutableListOf<Long>()
    val job =
      kotlinx.coroutines.CoroutineScope(dispatcher).launch {
        bus.switchToTranslate.collect { signals += it }
      }
    bus.publish("The deployment failed on staging.", true)
    dispatcher.scheduler.advanceUntilIdle()
    assertEquals(listOf("The deployment failed on staging."), calls)
    assertEquals(1, signals.size)
    job.cancel()
  }

  @Test
  fun bus_sameTextTwice_deliveredTwice() {
    val bus = IncomingTextBus()
    vm = TranslateViewModel(engine, usage, { copied += it }, clock, settings, bus)
    bus.publish("Hello", false)
    dispatcher.scheduler.advanceUntilIdle()
    vm.onInputChange("edited")
    bus.publish("Hello", false)
    dispatcher.scheduler.advanceUntilIdle()
    assertEquals("Hello", vm.state.value.input)
  }

  @Test
  fun textEngine_pickPersistsAndIsReadBackOnRecreate() =
    runTest(dispatcher) {
      advanceUntilIdle()
      assertEquals(TextEngine.OPENROUTER, vm.state.value.textEngine)
      vm.onTextEngineChange(TextEngine.MLKIT)
      advanceUntilIdle()
      assertEquals(TextEngine.MLKIT, settings.settings.first().textEngine)
      assertEquals(TextEngine.MLKIT, vm.state.value.textEngine)
      val vm2 = TranslateViewModel(engine, usage, { copied += it }, clock, settings)
      advanceUntilIdle()
      assertEquals(TextEngine.MLKIT, vm2.state.value.textEngine)
    }

  @Test
  fun textEngine_offlineOnlyLocksToMlKit() =
    runTest(dispatcher) {
      val locked = FakeSettingsRepository(AppSettings(offlineOnly = true))
      vm = TranslateViewModel(engine, usage, { copied += it }, clock, locked)
      advanceUntilIdle()
      assertTrue(vm.state.value.offlineOnly)
      assertEquals(TextEngine.MLKIT, vm.state.value.effectiveEngine)
      vm.onTextEngineChange(TextEngine.OPENROUTER)
      advanceUntilIdle()
      assertEquals(TextEngine.OPENROUTER, locked.settings.first().textEngine)
      assertEquals(TextEngine.MLKIT, vm.state.value.effectiveEngine)
    }

  @Test
  fun keepTermsOnByDefault() {
    dispatcher.scheduler.advanceUntilIdle()
    assertTrue(vm.state.value.keepTerms)
  }

  @Test
  fun toggleUpdatesRepository() =
    runTest(dispatcher) {
      advanceUntilIdle()
      vm.onKeepTermsChange(false)
      advanceUntilIdle()
      assertFalse(settings.settings.first().keepTerms)
      assertFalse(vm.state.value.keepTerms)
      vm.onKeepTermsChange(true)
      advanceUntilIdle()
      assertTrue(vm.state.value.keepTerms)
    }

  @Test
  fun stateReadBackOnRecreate() {
    vm.onKeepTermsChange(false)
    dispatcher.scheduler.advanceUntilIdle()
    val vm2 = TranslateViewModel(engine, usage, { copied += it }, clock, settings)
    dispatcher.scheduler.advanceUntilIdle()
    assertFalse(vm2.state.value.keepTerms)
  }

  private fun favoriteVm(history: FakeHistoryRepository) {
    vm =
      TranslateViewModel(
        HistoryRecordingTranslateEngine(engine, history, clock),
        usage,
        { copied += it },
        clock,
        settings,
        history = history,
      )
  }

  @Test
  fun favorite_togglesTheShownResultInHistory() =
    runTest(dispatcher) {
      val history = FakeHistoryRepository()
      favoriteVm(history)
      translate("The deployment failed on staging.")
      val id = vm.state.value.historyId
      assertEquals(history.observe("", false).first().single().id, id)
      assertFalse(vm.state.value.favorite)
      vm.onToggleFavorite()
      dispatcher.scheduler.advanceUntilIdle()
      assertTrue(vm.state.value.favorite)
      assertEquals(listOf(id), history.observe("", true).first().map { it.id })
      vm.onToggleFavorite()
      dispatcher.scheduler.advanceUntilIdle()
      assertFalse(vm.state.value.favorite)
      assertTrue(history.observe("", true).first().isEmpty())
    }

  @Test
  fun favorite_afterRowDeleted_starStaysUnsaved() =
    runTest(dispatcher) {
      val history = FakeHistoryRepository()
      favoriteVm(history)
      translate("The deployment failed on staging.")
      history.delete(vm.state.value.historyId!!)
      dispatcher.scheduler.advanceUntilIdle()
      vm.onToggleFavorite()
      dispatcher.scheduler.advanceUntilIdle()
      assertFalse(vm.state.value.favorite)
      assertEquals(null, vm.state.value.historyId)
      assertTrue(history.observe("", true).first().isEmpty())
    }

  @Test
  fun favorite_filledStarClearsWhenRowDeleted_andReturnsOnUndo() =
    runTest(dispatcher) {
      val history = FakeHistoryRepository()
      favoriteVm(history)
      translate("The deployment failed on staging.")
      val id = vm.state.value.historyId!!
      vm.onToggleFavorite()
      dispatcher.scheduler.advanceUntilIdle()
      assertTrue(vm.state.value.favorite)
      val item = history.observe("", false).first().single()
      history.delete(id)
      dispatcher.scheduler.advanceUntilIdle()
      assertFalse(vm.state.value.favorite)
      history.restore(item)
      dispatcher.scheduler.advanceUntilIdle()
      assertTrue(vm.state.value.favorite)
      assertEquals(id, vm.state.value.historyId)
    }

  @Test
  fun favorite_followsChangesMadeInHistory() =
    runTest(dispatcher) {
      val history = FakeHistoryRepository()
      favoriteVm(history)
      translate("The deployment failed on staging.")
      history.setFavorite(vm.state.value.historyId!!, true)
      dispatcher.scheduler.advanceUntilIdle()
      assertTrue(vm.state.value.favorite)
    }

  @Test
  fun favorite_resetByNewTranslationAndSwap() =
    runTest(dispatcher) {
      val history = FakeHistoryRepository()
      favoriteVm(history)
      translate("The deployment failed on staging.")
      vm.onToggleFavorite()
      dispatcher.scheduler.advanceUntilIdle()
      translate("We deploy to staging on Friday.")
      assertFalse(vm.state.value.favorite)
      assertEquals(history.observe("", false).first().first().id, vm.state.value.historyId)
      vm.onSwap()
      assertNull(vm.state.value.historyId)
      assertFalse(vm.state.value.favorite)
    }

  @Test
  fun favorite_withoutSavedResultDoesNothing() =
    runTest(dispatcher) {
      val history = FakeHistoryRepository()
      vm = TranslateViewModel(engine, usage, { copied += it }, clock, settings, history = history)
      translate("The deployment failed on staging.")
      assertNull(vm.state.value.historyId)
      vm.onToggleFavorite()
      dispatcher.scheduler.advanceUntilIdle()
      assertFalse(vm.state.value.favorite)
      assertTrue(history.observe("", true).first().isEmpty())
    }

  @Test
  fun favorite_presetResultKeepsItsHistoryId() {
    vm.onIncomingText(
      "Hello",
      autoTranslate = false,
      TranslateResult("Xin chào", TranslationSource.OPENROUTER, historyId = 7),
    )
    dispatcher.scheduler.advanceUntilIdle()
    assertEquals(7L, vm.state.value.historyId)
    assertFalse(vm.state.value.favorite)
  }
}
