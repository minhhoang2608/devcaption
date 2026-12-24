package io.github.minhhoang2608.devcaption.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KeyboardAwareSheetComposeTest {
  @get:Rule val rule = createComposeRule()

  private var sheet: KeyboardAwareSheet? = null
  private var scope: CoroutineScope? = null
  private var dismissed = 0

  private fun show() {
    rule.setContent {
      val s = rememberKeyboardAwareSheet { dismissed++ }
      sheet = s
      scope = rememberCoroutineScope()
      ModalBottomSheet(onDismissRequest = s.onDismissRequest, sheetState = s.sheetState) {
        Box(Modifier.fillMaxWidth().height(200.dp)) { Text("content") }
      }
    }
  }

  private fun advance(ms: Long) {
    repeat((ms / 100).toInt()) {
      rule.mainClock.advanceTimeBy(100)
      rule.waitForIdle()
    }
  }

  @Test
  fun aComposedSheetEndsExpanded_afterTheGrace() {
    show()
    advance(1_000)
    assertEquals(SheetValue.Expanded, sheet!!.sheetState.currentValue)
    assertEquals(0, dismissed)
  }

  @Test
  fun aSheetCutBackToHiddenWhileComposed_isExpandedAgain() {
    show()
    advance(1_000)
    // A hide that never went through onDismissRequest is the stale-state case.
    rule.runOnUiThread { scope!!.launch { sheet!!.sheetState.hide() } }
    advance(2_000)
    assertEquals(0, dismissed)
    assertEquals(false, sheet!!.dismissing)
    assertEquals(SheetValue.Expanded, sheet!!.sheetState.currentValue)
  }

  @Test
  fun aDismissalThroughOnDismissRequest_isNotExpandedAgain() {
    show()
    advance(1_000)
    val s = sheet!!
    rule.runOnUiThread {
      s.onDismissRequest()
      scope!!.launch { s.sheetState.hide() }
    }
    advance(2_000)
    assertEquals(1, dismissed)
    assertEquals(SheetValue.Hidden, s.sheetState.currentValue)
  }
}
