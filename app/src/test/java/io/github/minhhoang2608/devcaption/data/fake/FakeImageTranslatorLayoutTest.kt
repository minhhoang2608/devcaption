package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.image.BlockType
import io.github.minhhoang2608.devcaption.domain.image.ImageProgress
import io.github.minhhoang2608.devcaption.domain.image.ImageRef
import io.github.minhhoang2608.devcaption.domain.image.LayoutKind
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class FakeImageTranslatorLayoutTest {
  private fun done(layout: LayoutScenario?) = runBlocking {
    FakeImageTranslator(FakeImageSource(), FakeTextRecognizer(), 0, layout = layout)
      .translate(ImageRef("x"), null)
      .filterIsInstance<ImageProgress.Done>()
      .first()
      .result
  }

  @Test
  fun blogLayoutKeepsCodeUntranslated() {
    val r = done(LayoutScenario.BLOG)
    assertEquals(LayoutKind.AI, r.layoutKind)
    val code = r.blocks.first { it.type == BlockType.CODE }
    assertEquals("val x = 1", code.translation)
  }

  @Test
  fun deniedUploadGivesSimpleLayoutWithoutLayoutingStep() = runBlocking {
    val steps =
      FakeImageTranslator(
          FakeImageSource(),
          FakeTextRecognizer(),
          0,
          layout = LayoutScenario.CHAT,
          canSendImage = { false },
        )
        .translate(ImageRef("x"), null)
        .toList()
    assertEquals(false, steps.contains(ImageProgress.Layouting))
    assertEquals(LayoutKind.SIMPLE, (steps.last() as ImageProgress.Done).result.layoutKind)
  }

  @Test
  fun defaultStaysSimple() {
    assertEquals(LayoutKind.SIMPLE, done(null).layoutKind)
  }
}
