package io.github.minhhoang2608.devcaption.domain.image

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageModelTest {
  private fun line(i: Int, t: String) = RecognizedLine(i, t, TextBox(10, i * 10, 110, i * 10 + 5))

  @Test
  fun boxHasWidthAndHeight() {
    val box = TextBox(10, 20, 110, 70)
    assertEquals(100, box.width)
    assertEquals(50, box.height)
  }

  @Test
  fun blockTextJoinsLines() {
    assertEquals("a\nb", ImageBlock(listOf(line(1, "a"), line(2, "b"))).text)
  }

  @Test
  fun translationDefaultsToSimpleLayout() {
    val t =
      ImageTranslation(emptyList(), source = TranslationSource.MLKIT, direction = Direction.EN_VI)
    assertEquals(LayoutKind.SIMPLE, t.layoutKind)
  }

  @Test
  fun plainTextKeepsOrderAndFallsBackToSource() {
    val t =
      ImageTranslation(
        listOf(
          ImageBlock(listOf(line(1, "one")), translation = "một"),
          ImageBlock(listOf(line(2, "two"))),
        ),
        source = TranslationSource.OPENROUTER,
        direction = Direction.EN_VI,
      )
    assertEquals("một\ntwo", t.plainText())
  }
}
