package io.github.minhhoang2608.devcaption.domain.image.overlay

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.image.BlockType
import io.github.minhhoang2608.devcaption.domain.image.ImageBlock
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslation
import io.github.minhhoang2608.devcaption.domain.image.RecognizedLine
import io.github.minhhoang2608.devcaption.domain.image.TextBox
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private class Flat(
  private val color: Int = 0xFFF0F0F0.toInt(),
  override val width: Int = 400,
  override val height: Int = 300,
) : PixelSource {
  override fun pixel(x: Int, y: Int) = color
}

private val mono10 = TextMeasure { text, sp, w ->
  val perLine = maxOf(1, (w / (sp * 0.6f)).toInt())
  val lines = (text.length + perLine - 1) / perLine
  (lines * sp * 1.2f).toInt()
}

private fun block(
  i: Int,
  original: String,
  translation: String?,
  box: TextBox,
  type: BlockType = BlockType.PARAGRAPH,
) =
  ImageBlock(
    lines = listOf(RecognizedLine(i, original, box)),
    translation = translation,
    type = type,
  )

private fun tr(vararg blocks: ImageBlock) =
  ImageTranslation(
    blocks = blocks.toList(),
    source = TranslationSource.OPENROUTER,
    direction = Direction.EN_VI,
  )

private fun overlap(a: TextBox, b: TextBox) =
  a.left < b.right && a.right > b.left && a.top < b.bottom && a.bottom > b.top

class OverlayLayoutTest {
  @Test
  fun unchangedBlockIsNotCovered_butStillTappable() {
    val box = TextBox(10, 10, 200, 30)
    val plan =
      OverlayPlan.build(
        tr(block(1, "# backend-alerts", "  # backend-alerts ", box)),
        Flat(),
        mono10,
      )
    val p = OverlayLayout.place(plan, 1f, mono10).single()
    assertFalse(p.covered)
    assertNull(p.fit)
    assertEquals(box, p.rect)
  }

  @Test
  fun shortOneLineBoxGrowsIntoFreeSpaceAndFits() {
    // A 40 px wide box cannot hold the text on one line; free space on the right.
    val box = TextBox(10, 10, 50, 22)
    val text = "Đăng nhập lại"
    val plan = OverlayPlan.build(tr(block(1, "Sign in", text, box)), Flat(), mono10)
    val p = OverlayLayout.place(plan, 1f, mono10).single()
    assertTrue(p.covered)
    assertEquals(text, p.fit!!.text)
    assertTrue(p.fit!!.sizeSp >= 10f)
    assertTrue(p.rect.right > plan.entries.single().coverBox.right)
  }

  @Test
  fun truncatedCoverShowsAtLeastFirstWord() {
    val plan =
      OverlayPlan.build(
        tr(
          block(1, "x", "Phiên làm việc đã hết hạn rồi " + "a".repeat(80), TextBox(10, 10, 120, 24))
        ),
        Flat(),
        mono10,
      )
    for (p in OverlayLayout.place(plan, 1f, mono10)) {
      if (p.covered) {
        assertTrue(TextFit.showsFirstWord(p.fit!!, p.entry.translation))
        assertTrue(p.fit!!.text.removeSuffix("…").any { it.isLetterOrDigit() })
      }
    }
  }

  @Test
  fun oneLineBoxBlockedByNeighbourIsLeftUncovered() {
    val a = TextBox(10, 10, 30, 22)
    val plan =
      OverlayPlan.build(
        tr(
          block(1, "Hi", "Chuyển_đổi_rất_dài_không_vừa hộp", a),
          block(2, "right", "right", TextBox(32, 10, 390, 22)),
          block(3, "below", "below", TextBox(10, 24, 390, 36)),
          block(4, "above", "above", TextBox(0, 0, 400, 9)),
        ),
        Flat(),
        mono10,
      )
    val p = OverlayLayout.place(plan, 1f, mono10).first()
    assertFalse(p.covered)
    assertEquals(a, p.rect)
  }

  @Test
  fun coverBoxIsPaddedAndClampedToImage() {
    val box = TextBox(0, 5, 100, 25)
    val e = OverlayPlan.build(tr(block(1, "a", "b c", box)), Flat(), mono10).entries.single()
    assertEquals(0, e.coverBox.left)
    assertEquals(1, e.coverBox.top)
    assertEquals(29, e.coverBox.bottom)
    assertEquals(104, e.coverBox.right)
  }

  @Test
  fun paddingStopsAtNeighbourGlyphs() {
    val a = TextBox(10, 10, 100, 30)
    val b = TextBox(10, 31, 100, 50)
    val plan = OverlayPlan.build(tr(block(1, "a", "x", a), block(2, "b", "y", b)), Flat(), mono10)
    val ea = plan.entries[0]
    val eb = plan.entries[1]
    assertFalse(overlap(ea.coverBox, b))
    assertFalse(overlap(eb.coverBox, a))
  }

  @Test
  fun grownCoverNeverOverlapsNeighbour() {
    val plan =
      OverlayPlan.build(
        tr(
          block(1, "a", "Một bản dịch dài hơn hộp ban đầu rất nhiều", TextBox(10, 10, 60, 22)),
          block(2, "code", "code", TextBox(150, 8, 250, 24), BlockType.CODE),
          block(3, "b", "Một bản dịch khác cũng dài", TextBox(10, 40, 60, 52)),
        ),
        Flat(),
        mono10,
      )
    val placed = OverlayLayout.place(plan, 1f, mono10)
    for (p in placed.filter { it.covered }) {
      plan.obstacles.filter { it != p.entry.box }.forEach { assertFalse(overlap(p.rect, it)) }
      placed.filter { it !== p && it.covered }.forEach { assertFalse(overlap(p.rect, it.rect)) }
    }
  }

  @Test
  fun grownCoversWithTallLinesNeverOverlapEachOther() {
    val plan =
      OverlayPlan.build(
        tr(
          block(1, "a", "Một bản dịch dài hơn hộp ban đầu rất nhiều", TextBox(10, 10, 60, 46)),
          block(2, "b", "Một bản dịch khác cũng dài", TextBox(70, 10, 120, 46)),
          block(3, "c", "Một bản dịch nữa cũng khá dài", TextBox(10, 54, 60, 90)),
        ),
        Flat(),
        mono10,
      )
    val placed = OverlayLayout.place(plan, 1f, mono10)
    val covered = placed.filter { it.covered }
    for (p in covered) {
      covered.filter { it !== p }.forEach { assertFalse(overlap(p.rect, it.rect)) }
      plan.entries
        .filter { it !== p.entry && !it.unchanged }
        .forEach { assertFalse(overlap(p.rect, it.coverBox)) }
      plan.obstacles.filter { it != p.entry.box }.forEach { assertFalse(overlap(p.rect, it)) }
    }
  }

  @Test
  fun coverColourSampledOutsidePaddedBox() {
    val src =
      object : PixelSource {
        override val width = 400
        override val height = 300

        override fun pixel(x: Int, y: Int) =
          if (x in 8 until 112 && y in 8 until 32) 0xFFFFFFFF.toInt() else 0xFF202020.toInt()
      }
    val e =
      OverlayPlan.build(tr(block(1, "a", "b", TextBox(10, 10, 110, 30))), src, mono10)
        .entries
        .single()
    assertEquals(0xFF202020.toInt(), e.coverArgb)
  }

  @Test
  fun noCoverEverShowsAnEllipsisAlone_andNoneIsBelowTenSp() {
    for (w in listOf(4, 12, 30, 60, 120, 300)) {
      for (h in listOf(6, 12, 20, 60)) {
        for (text in listOf("Đăng nhập lại để tiếp tục", "a".repeat(200), "Xin chào", "—")) {
          val plan =
            OverlayPlan.build(
              tr(block(1, "orig", text, TextBox(20, 20, 20 + w, 20 + h))),
              Flat(),
              mono10,
            )
          for (k in listOf(0.25f, 0.5f, 1f)) {
            for (p in OverlayLayout.place(plan, k, mono10)) {
              if (!p.covered) continue
              val f = p.fit ?: continue
              assertTrue(f.sizeSp >= 10f)
              if (f.truncated) assertTrue(f.text.removeSuffix("…").any { it.isLetterOrDigit() })
            }
          }
        }
      }
    }
  }
}

class TextFitFirstWordTest {
  @Test
  fun showsFirstWordRejectsEllipsisOnly() {
    assertFalse(TextFit.showsFirstWord(FitResult(10f, "…", true), "Hello world"))
    assertFalse(TextFit.showsFirstWord(FitResult(10f, "He…", true), "Hello world"))
    assertTrue(TextFit.showsFirstWord(FitResult(10f, "Hello…", true), "Hello world"))
    assertTrue(TextFit.showsFirstWord(FitResult(10f, "Hello world", false), "Hello world"))
  }
}
