package io.github.minhhoang2608.devcaption.domain.image.overlay

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.image.BlockType
import io.github.minhhoang2608.devcaption.domain.image.ImageBlock
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslation
import io.github.minhhoang2608.devcaption.domain.image.LayoutKind
import io.github.minhhoang2608.devcaption.domain.image.RecognizedLine
import io.github.minhhoang2608.devcaption.domain.image.TextBox
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private class Solid(
  private val color: Int,
  override val width: Int = 400,
  override val height: Int = 300,
) : PixelSource {
  override fun pixel(x: Int, y: Int) = color
}

private val mono = TextMeasure { text, sp, w ->
  val perLine = maxOf(1, (w / (sp * 0.6f)).toInt())
  val lines = (text.length + perLine - 1) / perLine
  (lines * sp * 1.2f).toInt()
}

class ContrastColorTest {
  @Test
  fun darkCoverGetsWhiteAndLightGetsBlack() {
    assertEquals(ContrastColor.WHITE, ContrastColor.pick(0xFF1E1E1E.toInt()))
    assertEquals(ContrastColor.BLACK, ContrastColor.pick(0xFFF5F5F5.toInt()))
  }

  @Test
  fun contrastIsAtLeastFourAndHalfEvenForMidGrey() {
    val c = 0xFF777777.toInt()
    assertTrue(ContrastColor.contrast(c, ContrastColor.pick(c)) >= 4.5)
    assertEquals(21.0, ContrastColor.contrast(ContrastColor.BLACK, ContrastColor.WHITE), 0.001)
  }
}

class CoverColorTest {
  private val box = TextBox(10, 10, 50, 30)

  @Test
  fun ringNeverEntersBoxAndIsClamped() {
    val ring = CoverColor.ring(box, 400, 300)
    assertTrue(ring.none { (x, y) -> x in 10 until 50 && y in 10 until 30 })
    val edge = CoverColor.ring(TextBox(0, 0, 20, 10), 400, 300)
    assertTrue(edge.isNotEmpty())
    assertTrue(edge.all { (x, y) -> x >= 0 && y >= 0 })
  }

  @Test
  fun medianIgnoresOutliers() {
    val dark = 0xFF202020.toInt()
    val pixels = List(20) { dark } + List(3) { 0xFFFFFFFF.toInt() }
    assertEquals(dark, CoverColor.sample(pixels))
    assertEquals(0xFFFFFFFF.toInt(), CoverColor.sample(emptyList()))
  }

  @Test
  fun darkBackgroundWithLightTextGivesWhiteText() {
    val src =
      object : PixelSource {
        override val width = 400
        override val height = 300

        override fun pixel(x: Int, y: Int) =
          if (x in 10 until 50 && y in 10 until 30) 0xFFFFFFFF.toInt() else 0xFF202020.toInt()
      }
    val cover = CoverColor.sample(src, box)
    assertEquals(0xFF202020.toInt(), cover)
    assertEquals(ContrastColor.WHITE, ContrastColor.pick(cover))
  }
}

class TextFitTest {
  @Test
  fun shortTextKeepsMaxSize() {
    val r = TextFit.fit("Hi", 200, 40, mono)
    assertEquals(16f, r.sizeSp)
    assertFalse(r.truncated)
  }

  @Test
  fun longerTextShrinksWithoutTruncation() {
    val text = "a".repeat(40)
    val r = TextFit.fit(text, 100, 40, mono)
    assertTrue(r.sizeSp >= 10f && r.sizeSp < 16f)
    assertFalse(r.truncated)
    assertEquals(text, r.text)
  }

  @Test
  fun veryLongTextTruncatesAtMinSize() {
    val text = "word ".repeat(100)
    val r = TextFit.fit(text, 100, 40, mono)
    assertEquals(10f, r.sizeSp)
    assertTrue(r.truncated)
    assertTrue(r.text.endsWith("…"))
    assertTrue(mono.height(r.text, r.sizeSp, 100) <= 40)
  }
}

class OverlayPlanTest {
  private fun line(i: Int, t: String, b: TextBox) = RecognizedLine(i, t, b)

  private fun translation(kind: LayoutKind) =
    ImageTranslation(
      blocks =
        listOf(
          ImageBlock(
            lines =
              listOf(
                line(1, "Your session has expired.", TextBox(10, 10, 200, 30)),
                line(2, "Sign in again to continue.", TextBox(12, 32, 220, 52)),
              ),
            translation = "Phiên đã hết hạn. Đăng nhập lại để tiếp tục.",
          ),
          ImageBlock(
            lines = listOf(line(3, "ERR_SESSION_401", TextBox(10, 60, 150, 80))),
            type = BlockType.CODE,
          ),
        ),
      layoutKind = kind,
      source = TranslationSource.OPENROUTER,
      direction = Direction.EN_VI,
    )

  @Test
  fun codeBlocksAreSkippedAndBoxIsUnionOfLines() {
    val plan = OverlayPlan.build(translation(LayoutKind.AI), Solid(0xFF202020.toInt()), mono)
    assertEquals(1, plan.entries.size)
    val e = plan.entries.single()
    assertEquals(TextBox(10, 10, 220, 52), e.box)
    assertTrue(plan.entries.none { it.original == "ERR_SESSION_401" })
    assertEquals(ContrastColor.WHITE, e.textArgb)
  }

  @Test
  fun sameForAiAndSimpleAndDeterministic() {
    val px = Solid(0xFFF0F0F0.toInt())
    val ai = OverlayPlan.build(translation(LayoutKind.AI), px, mono)
    assertEquals(ai, OverlayPlan.build(translation(LayoutKind.SIMPLE), px, mono))
    assertEquals(ai, OverlayPlan.build(translation(LayoutKind.AI), px, mono))
  }

  @Test
  fun missingTranslationFallsBackToSource() {
    val t =
      ImageTranslation(
        blocks = listOf(ImageBlock(lines = listOf(line(1, "Hello", TextBox(0, 0, 100, 30))))),
        source = TranslationSource.OPENROUTER,
        direction = Direction.EN_VI,
      )
    assertEquals("Hello", OverlayPlan.build(t, Solid(-1), mono).entries.single().translation)
  }
}
