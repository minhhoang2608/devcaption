package io.github.minhhoang2608.devcaption.ui.image

import app.cash.turbine.test
import io.github.minhhoang2608.devcaption.data.fake.E2eImageScenario
import io.github.minhhoang2608.devcaption.data.fake.FakeImageSource
import io.github.minhhoang2608.devcaption.data.fake.FakeImageTranslator
import io.github.minhhoang2608.devcaption.data.fake.FakeOverlayLoader
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeTextRecognizer
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.data.fake.LayoutScenario
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.domain.TranslateError
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.VisionAiConsent
import io.github.minhhoang2608.devcaption.domain.image.ImageRef
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslator
import io.github.minhhoang2608.devcaption.domain.image.LayoutKind
import io.github.minhhoang2608.devcaption.ui.translate.Clipboard
import io.github.minhhoang2608.devcaption.ui.translate.TranslateErrorKind
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ImageViewModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val ref = ImageRef("content://media/1")
  private val copied = mutableListOf<String>()
  private val cleaned = mutableListOf<ImageRef>()
  private var cleanup: suspend (ImageRef) -> Unit = { cleaned += it }
  private val overlay = FakeOverlayLoader()
  private val clock = Clock.fixed(Instant.parse("2026-01-02T03:04:05Z"), ZoneOffset.UTC)

  @BeforeEach
  fun setUp() {
    Dispatchers.setMain(dispatcher)
  }

  @AfterEach
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun vm(
    scenario: E2eImageScenario = E2eImageScenario.NORMAL,
    translator: ImageTranslator =
      FakeImageTranslator(FakeImageSource(scenario), FakeTextRecognizer(scenario)),
    settings: FakeSettingsRepository =
      FakeSettingsRepository(AppSettings(visionAiConsent = VisionAiConsent.ALLOWED)),
  ) =
    ImageViewModel(
      ref,
      translator,
      FakeUsageCounter(),
      clock,
      Clipboard { copied += it },
      { cleanup(it) },
      CoroutineScope(dispatcher),
      settings,
      overlay,
    )

  /** The step alone: the picture and the step list change the state in between. */
  private fun steps(vm: ImageViewModel) = vm.state.map { it.step }.distinctUntilChanged()

  private val withLayout = listOf(ImageStep.Reading, ImageStep.Layouting, ImageStep.Translating)
  private val withoutLayout = listOf(ImageStep.Reading, ImageStep.Translating)

  private fun chat(settings: FakeSettingsRepository) =
    vm(
      translator =
        FakeImageTranslator(
          FakeImageSource(),
          FakeTextRecognizer(),
          layout = LayoutScenario.CHAT,
          canSendImage = { settings.settings.first().visionAiConsent == VisionAiConsent.ALLOWED },
        ),
      settings = settings,
    )

  @Test
  fun aiAllowed_layoutStepIsListedFromTheStart_andKeptWhenSwapping() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      val vm = chat(FakeSettingsRepository(AppSettings(visionAiConsent = VisionAiConsent.ALLOWED)))
      runCurrent()
      assertEquals(ImageStep.Reading, vm.state.value.step)
      assertEquals(withLayout, vm.state.value.processingSteps)
      advanceUntilIdle()
      vm.onSwap()
      runCurrent()
      assertEquals(ImageStep.Translating, vm.state.value.step)
      assertEquals(withLayout, vm.state.value.processingSteps)
    }

  @Test
  fun aiNotUsed_layoutStepIsNotListed() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      val allowed = AppSettings(visionAiConsent = VisionAiConsent.ALLOWED)
      listOf(
          AppSettings(visionAiConsent = VisionAiConsent.DENIED),
          allowed.copy(offlineOnly = true),
          allowed.copy(textEngine = TextEngine.MLKIT),
        )
        .forEach { settings ->
          val vm = vm(settings = FakeSettingsRepository(settings))
          runCurrent()
          assertEquals(ImageStep.Reading, vm.state.value.step)
          assertEquals(withoutLayout, vm.state.value.processingSteps, "$settings")
          advanceUntilIdle()
        }
    }

  @Test
  fun aiStepThatWasSkipped_leavesTheList() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      // AI is allowed, but this translator goes from reading straight to translating.
      val vm = vm()
      runCurrent()
      assertEquals(withLayout, vm.state.value.processingSteps)
      steps(vm).test {
        assertEquals(ImageStep.Reading, awaitItem())
        assertEquals(ImageStep.Translating, awaitItem())
        assertEquals(withoutLayout, vm.state.value.processingSteps)
        cancelAndIgnoreRemainingEvents()
      }
    }

  @Test
  fun pictureIsThereWhileReading_alsoBehindTheConsentDialog() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      val reading = vm()
      val asking = vm(settings = unset())
      runCurrent()
      assertEquals(ImageStep.Reading, reading.state.value.step)
      assertNotNull(reading.state.value.picture)
      assertTrue(asking.state.value.showConsentDialog)
      assertNotNull(asking.state.value.picture)
    }

  @Test
  fun readingThenTranslatingThenDone() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      val vm = vm()
      steps(vm).test {
        assertEquals(ImageStep.Reading, awaitItem())
        assertEquals(ImageStep.Translating, awaitItem())
        assertEquals(ImageStep.Done, awaitItem())
        val done = vm.state.value
        assertEquals(LayoutKind.SIMPLE, done.result?.layoutKind)
        assertEquals(TranslationSource.OPENROUTER, done.result?.source)
        cancelAndIgnoreRemainingEvents()
      }
    }

  @Test
  fun layoutingStepIsBusyBetweenReadingAndTranslating() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      val vm =
        vm(
          translator =
            FakeImageTranslator(
              FakeImageSource(),
              FakeTextRecognizer(),
              layout = LayoutScenario.CHAT,
            )
        )
      steps(vm).test {
        assertEquals(ImageStep.Reading, awaitItem())
        assertEquals(ImageStep.Layouting, awaitItem())
        assertTrue(vm.state.value.inProgress)
        assertEquals(ImageStep.Translating, awaitItem())
        assertEquals(ImageStep.Done, awaitItem())
        assertEquals(LayoutKind.AI, vm.state.value.result?.layoutKind)
        cancelAndIgnoreRemainingEvents()
      }
    }

  @Test
  fun doneKeepsCodeByteForByteAndTranslatesParagraph() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      val vm = vm()
      advanceUntilIdle()
      val texts = vm.state.value.result!!.blocks.map { it.translation }
      assertEquals(
        listOf("Phiên đăng nhập đã hết hạn. Hãy đăng nhập lại để tiếp tục.", "ERR_SESSION_401"),
        texts,
      )
      assertNotNull(vm.state.value.usage)
    }

  @Test
  fun cancelDuringReadingStopsAndCloses() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      val vm = vm()
      runCurrent()
      assertEquals(ImageStep.Reading, vm.state.value.step)
      vm.events.test {
        vm.onCancel()
        assertEquals(ImageEvent.Close, awaitItem())
      }
      advanceUntilIdle()
      assertEquals(ImageStep.Reading, vm.state.value.step)
    }

  @Test
  fun noTextAndOpenFailed() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      val empty = vm(E2eImageScenario.EMPTY)
      val bad = vm(E2eImageScenario.UNOPENABLE)
      advanceUntilIdle()
      assertEquals(ImageStep.NoText, empty.state.value.step)
      assertEquals(ImageStep.OpenFailed, bad.state.value.step)
    }

  @Test
  fun failureShowsErrorKind() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      val translator =
        FakeImageTranslator(
          FakeImageSource(),
          FakeTextRecognizer(),
          failWith = TranslateError.NoCredit,
        )
      val vm = vm(translator = translator)
      advanceUntilIdle()
      assertEquals(ImageStep.Failed, vm.state.value.step)
      assertEquals(TranslateErrorKind.NO_CREDIT, vm.state.value.error)
    }

  @Test
  fun swapRetranslatesWithoutReadingAgain() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      val vm = vm()
      advanceUntilIdle()
      vm.state.test {
        assertEquals(ImageStep.Done, awaitItem().step)
        vm.onSwap()
        val steps = mutableListOf<ImageStep>()
        steps += awaitItem().step
        advanceUntilIdle()
        while (true) {
          val item = awaitItem()
          steps += item.step
          if (item.step == ImageStep.Done) break
        }
        assertTrue(ImageStep.Reading !in steps, "steps: $steps")
        assertEquals(ImageStep.Translating, steps.first())
        assertEquals(Direction.VI_EN, vm.state.value.direction)
        assertEquals(Direction.VI_EN, vm.state.value.result?.direction)
        cancelAndIgnoreRemainingEvents()
      }
    }

  @Test
  fun copyPutsPlainTextOnClipboard() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      val vm = vm()
      advanceUntilIdle()
      vm.events.test {
        vm.onCopy()
        assertEquals(ImageEvent.Copied, awaitItem())
      }
      assertEquals(
        listOf("Phiên đăng nhập đã hết hạn. Hãy đăng nhập lại để tiếp tục.\nERR_SESSION_401"),
        copied,
      )
    }

  @Test
  fun pickAnotherEmitsEvent() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      val vm = vm()
      vm.events.test {
        vm.onPickAnother()
        assertEquals(ImageEvent.PickAnother, awaitItem())
      }
    }

  @Test
  fun notCleanedUntilCleared() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      val vm = vm()
      advanceUntilIdle()
      // A configuration change disposes the composable but keeps the ViewModel.
      assertEquals(emptyList<ImageRef>(), cleaned)
      clear(vm)
      advanceUntilIdle()
      assertEquals(listOf(ref), cleaned)
    }

  @Test
  fun suspendingCleanupSurvivesViewModelScope() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      cleanup = {
        kotlinx.coroutines.delay(100)
        cleaned += it
      }
      val vm = vm()
      advanceUntilIdle()
      clear(vm)
      advanceTimeBy(50)
      assertEquals(emptyList<ImageRef>(), cleaned)
      advanceUntilIdle()
      assertEquals(listOf(ref), cleaned)
    }

  private fun clear(vm: ImageViewModel) {
    val store = androidx.lifecycle.ViewModelStore()
    store.put("image", vm)
    store.clear()
  }

  private fun unset() = FakeSettingsRepository(AppSettings(visionAiConsent = VisionAiConsent.UNSET))

  private suspend fun consent(r: FakeSettingsRepository) = r.settings.first().visionAiConsent

  @Test
  fun unsetConsent_showsDialogAndHoldsTranslation() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      val repo = unset()
      val vm = vm(settings = repo)
      advanceUntilIdle()
      assertTrue(vm.state.value.showConsentDialog)
      assertEquals(ImageStep.Reading, vm.state.value.step)
      assertEquals(VisionAiConsent.UNSET, consent(repo))
    }

  @Test
  fun allow_savesAllowed_hidesDialog_andTranslates() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      val repo = unset()
      val vm = vm(settings = repo)
      advanceUntilIdle()
      vm.onConsent(true)
      advanceUntilIdle()
      assertEquals(VisionAiConsent.ALLOWED, consent(repo))
      assertFalse(vm.state.value.showConsentDialog)
      assertEquals(ImageStep.Done, vm.state.value.step)
    }

  @Test
  fun deny_savesDenied_andStillTranslates() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      val repo = unset()
      val vm = vm(settings = repo)
      advanceUntilIdle()
      vm.onConsent(false)
      advanceUntilIdle()
      assertEquals(VisionAiConsent.DENIED, consent(repo))
      assertFalse(vm.state.value.showConsentDialog)
      assertEquals(ImageStep.Done, vm.state.value.step)
    }

  @Test
  fun storedChoice_neverShowsDialog() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      for (c in listOf(VisionAiConsent.ALLOWED, VisionAiConsent.DENIED)) {
        val vm = vm(settings = FakeSettingsRepository(AppSettings(visionAiConsent = c)))
        advanceUntilIdle()
        assertFalse(vm.state.value.showConsentDialog)
        assertEquals(ImageStep.Done, vm.state.value.step)
      }
    }

  @Test
  fun secondConsentCall_isIgnored() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      val repo = unset()
      val vm = vm(settings = repo)
      advanceUntilIdle()
      vm.onConsent(true)
      vm.onConsent(false)
      advanceUntilIdle()
      assertEquals(VisionAiConsent.ALLOWED, consent(repo))
    }

  @Test
  fun togglingViewsNeverTranslatesAgainAndKeepsUsage() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      var translateCalls = 0
      val inner =
        FakeImageTranslator(
          FakeImageSource(E2eImageScenario.NORMAL),
          FakeTextRecognizer(E2eImageScenario.NORMAL),
        )
      val counting =
        object : ImageTranslator {
          override fun translate(ref: ImageRef, direction: Direction?) =
            inner.translate(ref, direction).also { translateCalls++ }
        }
      val vm = vm(translator = counting)
      advanceUntilIdle()
      val before = vm.state.value
      repeat(3) {
        vm.onViewChange(ImageView.Overlay)
        advanceUntilIdle()
        vm.onViewChange(ImageView.Layout)
        advanceUntilIdle()
      }
      val after = vm.state.value
      assertEquals(before.usage, after.usage)
      assertEquals(before.result, after.result)
      assertEquals(ImageStep.Done, after.step)
      assertEquals(1, translateCalls)
      assertEquals(1, overlay.calls)
      assertNotNull(after.overlay)
    }

  @Test
  fun pieceTapOpensOnePiece_andNewResultClearsOverlay() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      val vm = vm()
      advanceUntilIdle()
      vm.onViewChange(ImageView.Overlay)
      advanceUntilIdle()
      vm.onPieceTap(0)
      assertEquals(0, vm.state.value.selectedPiece)
      vm.onPieceClose()
      assertEquals(null, vm.state.value.selectedPiece)
      // The sheet can report its end twice: that must not open it again.
      vm.onPieceClose()
      assertEquals(null, vm.state.value.selectedPiece)
      vm.onPieceTap(0)
      vm.onSwap()
      advanceUntilIdle()
      assertEquals(null, vm.state.value.selectedPiece)
      // Overlay is shown, so it is rebuilt for the swapped result.
      assertNotNull(vm.state.value.overlay)
      assertEquals(2, overlay.calls)
      assertEquals(ImageView.Overlay, vm.state.value.view)
    }

  @Test
  fun pieceCopy_copiesOnlyThatPiece() =
    kotlinx.coroutines.test.runTest(dispatcher) {
      val vm = vm()
      advanceUntilIdle()
      vm.onPieceCopy()
      assertEquals(emptyList<String>(), copied)
      vm.onPieceTap(0)
      vm.events.test {
        vm.onPieceCopy()
        assertEquals(ImageEvent.Copied, awaitItem())
      }
      assertEquals(listOf("Phiên đăng nhập đã hết hạn. Hãy đăng nhập lại để tiếp tục."), copied)
    }
}
