package io.github.minhhoang2608.devcaption.ui.glossary

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import io.github.minhhoang2608.devcaption.ui.components.SheetBottomTarget
import io.github.minhhoang2608.devcaption.ui.components.needsResettle
import io.github.minhhoang2608.devcaption.ui.components.nextExtraPaddingPx
import io.github.minhhoang2608.devcaption.ui.components.overlapPx
import io.github.minhhoang2608.devcaption.ui.components.shouldSettleAfterKeyboardClosed
import io.github.minhhoang2608.devcaption.ui.components.surplusPx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalMaterial3Api::class)
class GlossarySheetTest {
  private fun needs(
    targetBottom: Float = 488f,
    window: Int = 640,
    ime: Int = 235,
    target: SheetValue = SheetValue.Expanded,
    current: SheetValue = SheetValue.Expanded,
    visible: Boolean = true,
  ) = needsResettle(targetBottom, window, ime, target, current, visible)

  @Test
  fun `a button under the keyboard settles the sheet again`() {
    assertTrue(needs())
  }

  @Test
  fun `a button above the keyboard is left alone`() {
    assertFalse(needs(targetBottom = 400f))
  }

  @Test
  fun `a button right at the keyboard top is within tolerance`() {
    assertFalse(needs(targetBottom = 405.5f))
  }

  @Test
  fun `no keyboard means nothing to do`() {
    assertFalse(needs(ime = 0))
  }

  @Test
  fun `an unknown button position is left alone`() {
    assertFalse(needs(targetBottom = SheetBottomTarget.UNKNOWN))
  }

  @Test
  fun `a dismissing sheet is left alone`() {
    assertFalse(needs(target = SheetValue.Hidden))
  }

  @Test
  fun `a sheet that is not visible is left alone`() {
    assertFalse(needs(visible = false))
  }

  @Test
  fun `a sheet that still animates is left alone`() {
    assertFalse(needs(current = SheetValue.Hidden))
  }

  @Test
  fun `overlap is the distance the button must move up`() {
    assertEquals(83, overlapPx(488f, 640, 235))
    assertEquals(0, overlapPx(400f, 640, 235))
    assertEquals(0, overlapPx(488f, 640, 0))
    assertEquals(0, overlapPx(SheetBottomTarget.UNKNOWN, 640, 235))
  }

  @Test
  fun `padding grows by the overlap and resets when the keyboard closes`() {
    // The Compose inset is 0 while the root inset is 235: only the root value drives the padding.
    val first = nextExtraPaddingPx(0, overlapPx(488f, 640, maxOf(0, 235)), 235)
    assertEquals(83, first)
    // After the padding the button moved up: no overlap, the padding stays.
    assertEquals(83, nextExtraPaddingPx(first, overlapPx(405f, 640, 235), 235))
    assertEquals(0, nextExtraPaddingPx(first, 0, 0))
  }

  @Test
  fun `padding shrinks when the button floats far above the keyboard`() {
    val surplus = surplusPx(80f, 640, 280, 256)
    assertEquals(-256, surplus)
    assertEquals(-100, surplusPx(244f, 640, 280, 256))
    assertEquals(0, surplusPx(350f, 640, 280, 256))
    assertEquals(0, surplusPx(80f, 640, 280, 0))
    assertEquals(0, nextExtraPaddingPx(100, surplus, 280))
  }

  @Test
  fun `keyboard closing on an open sheet settles it again`() {
    assertTrue(shouldSettleAfterKeyboardClosed(280, 0, open = true))
  }

  @Test
  fun `keyboard still open, already closed or sheet not open is left alone`() {
    assertFalse(shouldSettleAfterKeyboardClosed(280, 200, open = true))
    assertFalse(shouldSettleAfterKeyboardClosed(0, 0, open = true))
    assertFalse(shouldSettleAfterKeyboardClosed(280, 0, open = false))
  }
}
