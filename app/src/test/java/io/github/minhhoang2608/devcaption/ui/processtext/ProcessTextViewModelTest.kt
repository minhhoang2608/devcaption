package io.github.minhhoang2608.devcaption.ui.processtext

import io.github.minhhoang2608.devcaption.data.fake.FakeTranslateEngine
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.ProtectedTranslateEngine
import io.github.minhhoang2608.devcaption.domain.TranslateEngine
import io.github.minhhoang2608.devcaption.domain.TranslateError
import io.github.minhhoang2608.devcaption.domain.TranslateResult
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.ui.translate.IncomingTextBus
import io.github.minhhoang2608.devcaption.ui.translate.TranslateErrorKind
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProcessTextViewModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val engine = FakeTranslateEngine()
  private val usage = FakeUsageCounter(dailyCap = 1000)
  private val copied = mutableListOf<String>()
  private val bus = IncomingTextBus()
  private val clock = Clock.fixed(Instant.parse("2026-01-02T03:04:05Z"), ZoneOffset.UTC)
  private lateinit var vm: ProcessTextViewModel

  @BeforeEach
  fun setUp() {
    Dispatchers.setMain(dispatcher)
    vm = ProcessTextViewModel(engine, usage, { copied += it }, clock, bus)
  }

  @AfterEach
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun run() = dispatcher.scheduler.advanceUntilIdle()

  @Test
  fun translatesSelectedText() {
    vm.start("The deployment failed on staging.")
    assertTrue(vm.state.value.loading)
    run()
    val s = vm.state.value
    assertFalse(s.loading)
    assertEquals("Triển khai thất bại trên staging.", s.result?.text)
    assertEquals(TranslationSource.OPENROUTER, s.result?.source)
  }

  @Test
  fun doesNotRecordOpenRouterUsageItself() {
    vm.start("The deployment failed on staging.")
    run()
    kotlinx.coroutines.test.runTest { assertEquals(0, usage.usage(clock.instant()).calls) }
  }

  @Test
  fun startIsIdempotentPerText() {
    vm.start("The deployment failed on staging.")
    run()
    vm.start("The deployment failed on staging.")
    run()
    kotlinx.coroutines.test.runTest { assertEquals(0, usage.usage(clock.instant()).calls) }
  }

  @Test
  fun mapsErrors() {
    engine.failWith(TranslateError.NoCredit)
    vm.start("hello there")
    run()
    assertEquals(TranslateErrorKind.NO_CREDIT, vm.state.value.error)
    assertFalse(vm.state.value.loading)
  }

  @Test
  fun copyPutsTranslationOnClipboard() {
    vm.start("The deployment failed on staging.")
    run()
    vm.onCopy()
    assertEquals(listOf("Triển khai thất bại trên staging."), copied)
  }

  @Test
  fun copyBeforeResultDoesNothing() {
    vm.start("The deployment failed on staging.")
    vm.onCopy()
    assertTrue(copied.isEmpty())
  }

  @Test
  fun openInAppPublishesTextAndPreset() {
    vm.start("The deployment failed on staging.")
    run()
    vm.onOpenInApp()
    val pending = bus.pending.value
    assertNotNull(pending)
    assertEquals("The deployment failed on staging.", pending!!.text)
    assertFalse(pending.autoTranslate)
    assertEquals("Triển khai thất bại trên staging.", pending.preset?.text)
  }

  @Test
  fun mlKitSourceIsReported() {
    engine.source = TranslationSource.MLKIT
    vm.start("hello there")
    run()
    assertEquals(TranslationSource.MLKIT, vm.state.value.result?.source)
  }

  @Test
  fun keepsBacktickedCommandByteForByte() {
    val seen = mutableListOf<String>()
    val fake = FakeTranslateEngine()
    val recording =
      object : TranslateEngine {
        override suspend fun translate(text: String, direction: Direction): TranslateResult {
          seen += text
          return fake.translate(text, direction)
        }
      }
    val protectedVm =
      ProcessTextViewModel(ProtectedTranslateEngine(recording), usage, { copied += it }, clock, bus)
    protectedVm.start("Run `kubectl get pods` to list them.")
    run()
    val text = protectedVm.state.value.result?.text
    assertEquals("[VI] Run `kubectl get pods` to list them.", text)
    assertTrue(text!!.contains("`kubectl get pods`"))
    assertFalse(text.contains("\u27E6"))
    assertEquals(1, seen.size)
    assertFalse(seen.single().contains("kubectl get pods"))
  }
}
