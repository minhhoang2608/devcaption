package io.github.minhhoang2608.devcaption.ui.nav

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import io.github.minhhoang2608.devcaption.ui.live.ListeningBar
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.theme.FloatingShadowTokens
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The floating bars get an outline and a shadow (#662). Pixel capture is not reliable under
 * Robolectric here, so the look is a real-device check; these tests pin the tokens and that the
 * bars still lay out the same.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp")
class FloatingBarEdgeTest {
  @get:Rule val rule = createComposeRule()

  @Test
  fun tabBar_isTaggedAndKeepsItsSize() {
    rule.setContent { DevCaptionTheme { FloatingTabBar(TopLevelTab.entries.first(), {}) } }
    rule.onNodeWithTag("tab_bar").assertIsDisplayed()
    val bounds = rule.onNodeWithTag("tab_bar").getUnclippedBoundsInRoot()
    // 360dp wide minus the 12dp margins; the 1dp border adds no layout space.
    assertEquals(336.dp, bounds.width)
  }

  @Test
  fun listeningBar_stillShowsWithShadow() {
    rule.setContent { DevCaptionTheme { ListeningBar(60, {}) } }
    rule.onNodeWithTag("listening_bar").assertIsDisplayed()
    assertEquals(336.dp, rule.onNodeWithTag("listening_bar").getUnclippedBoundsInRoot().width)
  }

  @Test
  fun floatingShadowTokens_matchMockup() {
    assertEquals(4.dp, FloatingShadowTokens.OffsetY)
    assertEquals(12.dp, FloatingShadowTokens.Blur)
    assertEquals(0x3D103282, FloatingShadowTokens.Color.toArgb())
  }
}
