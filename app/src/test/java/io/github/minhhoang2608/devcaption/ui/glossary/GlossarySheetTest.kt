package io.github.minhhoang2608.devcaption.ui.glossary

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalMaterial3Api::class)
class GlossarySheetTest {
  @Test
  fun `an open sheet settles again`() {
    assertTrue(shouldResettle(SheetValue.Expanded, visible = true))
  }

  @Test
  fun `a dismissing sheet is left alone`() {
    assertFalse(shouldResettle(SheetValue.Hidden, visible = true))
  }

  @Test
  fun `a sheet that is not visible is left alone`() {
    assertFalse(shouldResettle(SheetValue.Expanded, visible = false))
  }
}
