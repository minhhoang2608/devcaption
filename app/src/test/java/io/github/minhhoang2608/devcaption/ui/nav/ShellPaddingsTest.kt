package io.github.minhhoang2608.devcaption.ui.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShellPaddingsTest {
  @get:Rule val rule = createComposeRule()

  private val tab = TopLevelTab.History.route
  private val tabBars = PaddingValues(start = 8.dp, top = 64.dp, end = 48.dp, bottom = 80.dp)

  @Test
  fun aTabKeepsItsSpace_whenTheBarsChangeForASubScreen() {
    val paddings = ShellPaddings()
    paddings.update(shellChrome(tab), tabBars, LayoutDirection.Ltr)
    val subBars = PaddingValues(top = 24.dp, end = 48.dp)
    paddings.update(shellChrome(TRANSCRIPT_ROUTE), subBars, LayoutDirection.Ltr)
    assertEquals(tabBars, paddings.of(tab))
    assertEquals(subBars, paddings.of(TRANSCRIPT_ROUTE))
  }

  @Test
  fun aRouteNotShownYet_usesTheLatestSpace() {
    val paddings = ShellPaddings()
    paddings.update(shellChrome(tab), tabBars, LayoutDirection.Ltr)
    assertEquals(tabBars, paddings.of(SETTINGS_ROUTE))
  }

  /** In landscape the system bar is on a side. A screen's own top bar must not add insets again. */
  @Test
  fun page_leavesAllFourSidesFree_andConsumesTheInsets() {
    val bars = PaddingValues(start = 8.dp, top = 24.dp, end = 48.dp, bottom = 16.dp)
    val paddings = ShellPaddings()
    paddings.update(shellChrome(TRANSCRIPT_ROUTE), bars, LayoutDirection.Ltr)
    rule.setContent {
      Box(Modifier.fillMaxSize().testTag("window")) {
        ShellPage(TRANSCRIPT_ROUTE, paddings) {
          Box(
            Modifier.windowInsetsPadding(
                WindowInsets(left = 8.dp, top = 24.dp, right = 48.dp, bottom = 16.dp)
              )
              .fillMaxSize()
              .testTag("content")
          )
        }
      }
    }
    val window = rule.onNodeWithTag("window").getUnclippedBoundsInRoot()
    val content = rule.onNodeWithTag("content").getUnclippedBoundsInRoot()
    assertEquals(8f, content.left.value, 0.5f)
    assertEquals(24f, content.top.value, 0.5f)
    assertEquals(48f, (window.right - content.right).value, 0.5f)
    assertEquals(16f, (window.bottom - content.bottom).value, 0.5f)
  }

  @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
  @Test
  fun shellTopBarColors_containerAndScrolledAreTransparent() {
    lateinit var colors: androidx.compose.material3.TopAppBarColors
    rule.setContent { colors = shellTopBarColors() }
    assertEquals(androidx.compose.ui.graphics.Color.Transparent, colors.containerColor)
    assertEquals(androidx.compose.ui.graphics.Color.Transparent, colors.scrolledContainerColor)
  }
}
