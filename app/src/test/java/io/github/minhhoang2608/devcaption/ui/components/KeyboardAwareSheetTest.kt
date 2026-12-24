package io.github.minhhoang2608.devcaption.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalMaterial3Api::class)
class KeyboardAwareSheetTest {
  private fun action(
    current: SheetValue,
    target: SheetValue,
    dismissing: Boolean = false,
    stuckMs: Long = 100,
  ) = stuckSheetAction(current, target, dismissing, stuckMs)

  @Test
  fun `a composed sheet stuck on Hidden is expanded`() {
    assertEquals(SheetFix.Expand, action(SheetValue.Hidden, SheetValue.Hidden))
  }

  @Test
  fun `an interrupted show is expanded after the grace but not inside it`() {
    assertEquals(SheetFix.Expand, action(SheetValue.Hidden, SheetValue.Expanded))
    assertEquals(SheetFix.None, action(SheetValue.Hidden, SheetValue.Expanded, stuckMs = 50))
  }

  @Test
  fun `a dismissing sheet is never expanded`() {
    for (c in SheetValue.entries) for (t in SheetValue.entries) {
      assertEquals(SheetFix.None, action(c, t, dismissing = true))
    }
  }

  @Test
  fun `a settled or user-hidden sheet is left alone`() {
    assertEquals(SheetFix.None, action(SheetValue.Expanded, SheetValue.Expanded))
    assertEquals(SheetFix.None, action(SheetValue.Expanded, SheetValue.Hidden))
  }

  @Test
  fun `a target under the keyboard is settled whatever the sheet state says`() {
    // The bug: the state said Hidden while the sheet was drawn expanded.
    assertTrue(needsResettle(488f, 640, 235, visible = true))
  }

  @Test
  fun `a sheet that is not open is not settled`() {
    assertFalse(needsResettle(488f, 640, 235, visible = false))
  }

  @Test
  fun `keyboard closing on an open sheet settles it`() {
    assertTrue(shouldSettleAfterKeyboardClosed(280, 0, open = true))
    assertFalse(shouldSettleAfterKeyboardClosed(280, 0, open = false))
  }
}
