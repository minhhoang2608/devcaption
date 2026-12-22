package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.image.ImageOpenError
import io.github.minhhoang2608.devcaption.domain.image.ImageProgress
import io.github.minhhoang2608.devcaption.domain.image.ImageRef
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FakeImageFakesTest {
  private val ref = ImageRef("content://x/1")

  private fun translator(s: E2eImageScenario, rec: FakeTextRecognizer = FakeTextRecognizer(s)) =
    FakeImageTranslator(FakeImageSource(s), rec)

  @Test
  fun recognizerReturnsFixtureInReadingOrder() = runTest {
    val image = FakeImageSource().open(ref)
    val lines = FakeTextRecognizer().recognize(image)
    assertEquals(listOf(1, 2), lines.map { it.index })
    assertEquals("Your session has expired. Sign in again to continue.", lines[0].text)
    assertEquals("ERR_SESSION_401", lines[1].text)
    assertTrue(lines[0].box.bottom <= lines[1].box.top)
  }

  @Test
  fun recognizerEmptyMode() = runTest {
    val image = FakeImageSource().open(ref)
    assertTrue(FakeTextRecognizer(E2eImageScenario.EMPTY).recognize(image).isEmpty())
  }

  @Test
  fun sourceOpensOrThrows() = runTest {
    val src = FakeImageSource()
    assertEquals(1080, src.open(ref).width)
    assertEquals(listOf(ref), src.opened)
    val failing = FakeImageSource(E2eImageScenario.UNOPENABLE)
    try {
      failing.open(ref)
      throw AssertionError("expected ImageOpenError")
    } catch (_: ImageOpenError) {}
  }

  @Test
  fun scenarioFromArg() {
    assertEquals(E2eImageScenario.EMPTY, E2eImageScenario.fromArg("empty"))
    assertEquals(E2eImageScenario.UNOPENABLE, E2eImageScenario.fromArg("UNOPENABLE"))
    assertEquals(E2eImageScenario.NORMAL, E2eImageScenario.fromArg("nope"))
    assertEquals(E2eImageScenario.NORMAL, E2eImageScenario.fromArg(null))
  }

  @Test
  fun translatorEmitsReadingTranslatingDone() = runTest {
    val events = translator(E2eImageScenario.NORMAL).translate(ref, Direction.EN_VI).toList()
    assertEquals(ImageProgress.Reading, events[0])
    assertEquals(ImageProgress.Translating, events[1])
    val done = (events[2] as ImageProgress.Done).result
    assertEquals(3, events.size)
    assertEquals(Direction.EN_VI, done.direction)
    assertEquals(TranslationSource.OPENROUTER, done.source)
    assertEquals("ERR_SESSION_401", done.blocks[1].translation)
    assertEquals(
      "Phiên đăng nhập đã hết hạn. Hãy đăng nhập lại để tiếp tục.",
      done.blocks[0].translation,
    )
  }

  @Test
  fun translatorEmptyAndUnopenable() = runTest {
    assertEquals(
      listOf(ImageProgress.Reading, ImageProgress.NoText),
      translator(E2eImageScenario.EMPTY).translate(ref).toList(),
    )
    assertEquals(
      listOf(ImageProgress.Reading, ImageProgress.OpenFailed),
      translator(E2eImageScenario.UNOPENABLE).translate(ref).toList(),
    )
  }

  @Test
  fun translatorReportsScriptedFailure() = runTest {
    val boom = IllegalStateException("boom")
    val t = translator(E2eImageScenario.NORMAL).apply { failWith = boom }
    val last = t.translate(ref).toList().last()
    assertEquals(ImageProgress.Failed(boom), last)
  }

  @Test
  fun cancelAfterReadingStopsTheFlow() =
    runTest(StandardTestDispatcher()) {
      val rec = FakeTextRecognizer()
      val events = mutableListOf<ImageProgress>()
      val job = launch {
        translator(E2eImageScenario.NORMAL, rec).translate(ref).collect { events += it }
      }
      runCurrent()
      assertEquals(listOf<ImageProgress>(ImageProgress.Reading), events)
      job.cancel()
      advanceTimeBy(10_000)
      assertEquals(listOf<ImageProgress>(ImageProgress.Reading), events)
      assertEquals(0, rec.calls)
    }
}
