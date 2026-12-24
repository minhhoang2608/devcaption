package io.github.minhhoang2608.devcaption.ui.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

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

  /** On a tab the page reaches the window bottom; the bar height is given as an inset. */
  @Test
  fun page_onATab_extendsToTheBottom_andProvidesTheInset() {
    val paddings = ShellPaddings()
    paddings.update(shellChrome(tab), tabBars, LayoutDirection.Ltr)
    var inset = 0.dp
    rule.setContent {
      Box(Modifier.fillMaxSize().testTag("window")) {
        ShellPage(tab, paddings) {
          inset = LocalShellBottomInset.current
          Box(Modifier.fillMaxSize().testTag("content"))
        }
      }
    }
    val window = rule.onNodeWithTag("window").getUnclippedBoundsInRoot()
    val content = rule.onNodeWithTag("content").getUnclippedBoundsInRoot()
    assertEquals(window.bottom.value, content.bottom.value, 0.5f)
    assertEquals(64f, content.top.value, 0.5f)
    assertEquals(80f, inset.value, 0.01f)
  }

  /** Draws a solid red area, [dx]/[dy] px away from a 100 x 100 page, through the page's clip. */
  private fun drawnThroughClip(dx: Float, dy: Float): androidx.compose.ui.graphics.PixelMap {
    val bitmap = ImageBitmap(300, 300)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), Size(100f, 100f)) {
      translate(100f, 100f) {
        clipToTopEdge { drawRect(Color.Red, Offset(dx, dy), Size(100f, 100f)) }
      }
    }
    return bitmap.toPixelMap()
  }

  /** The bar is transparent: content scrolled above the page's top edge must not show through. */
  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun clip_cutsTheTopEdge() {
    val map = drawnThroughClip(dx = 0f, dy = -50f)
    assertEquals(Color.Red, map[150, 110])
    assertTrue((50..99).all { map[150, it] != Color.Red })
  }

  /** The navigation slide moves a page sideways and down, so those sides stay open. */
  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun clip_leavesTheSidesAndBottomOpen() {
    val map = drawnThroughClip(dx = 50f, dy = 50f)
    assertEquals("right of the page", Color.Red, map[220, 160])
    assertEquals("below the page", Color.Red, map[160, 220])
    val left = drawnThroughClip(dx = -50f, dy = 0f)
    assertEquals("left of the page", Color.Red, left[70, 150])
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
