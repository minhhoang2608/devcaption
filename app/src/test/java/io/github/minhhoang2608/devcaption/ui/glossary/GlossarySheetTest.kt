package io.github.minhhoang2608.devcaption.ui.glossary

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import io.github.minhhoang2608.devcaption.ui.components.SheetBottomTarget
import io.github.minhhoang2608.devcaption.ui.components.needsResettle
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
}
