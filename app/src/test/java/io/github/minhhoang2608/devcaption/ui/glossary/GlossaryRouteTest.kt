package io.github.minhhoang2608.devcaption.ui.glossary

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.AppContainer
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = DevCaptionApp::class)
class GlossaryRouteTest {
  @get:Rule val rule = createComposeRule()

  /** The app container uses Room outside E2E; this test needs the seeded Fake glossary. */
  @Before
  fun useFakeGlossary() {
    val app = ApplicationProvider.getApplicationContext<DevCaptionApp>()
    DevCaptionApp::class.java.getDeclaredField("container").apply {
      isAccessible = true
      set(app, AppContainer(app, isE2E = true))
    }
  }

  private fun rowCount() = rule.onAllNodes(hasTestTag("glossary_row_3")).fetchSemanticsNodes().size

  private fun deleteBacklog() {
    rule.onNodeWithTag("glossary_delete_3").performClick()
    rule.mainClock.advanceTimeBy(500)
    rule.waitForIdle()
  }

  @Test
  fun deleteThenUndo_bringsRowBack() {
    rule.mainClock.autoAdvance = false
    rule.setContent { DevCaptionTheme { GlossaryRoute() } }
    rule.mainClock.advanceTimeBy(500)
    assertEquals(1, rowCount())
    deleteBacklog()
    assertEquals(0, rowCount())
    rule.onNodeWithText("Hoàn tác").performClick()
    rule.mainClock.advanceTimeBy(2_000)
    rule.waitForIdle()
    org.robolectric.shadows.ShadowLooper.idleMainLooper()
    rule.mainClock.advanceTimeBy(500)
    rule.waitForIdle()
    rule.mainClock.autoAdvance = true
    rule.waitForIdle()
    rule.waitUntil(5_000) { rowCount() == 1 }
    assertEquals(1, rowCount())
  }

  @Test
  fun deleteWithoutUndo_staysDeleted() {
    rule.mainClock.autoAdvance = false
    rule.setContent { DevCaptionTheme { GlossaryRoute() } }
    rule.mainClock.advanceTimeBy(500)
    deleteBacklog()
    rule.mainClock.advanceTimeBy(10_000)
    rule.waitForIdle()
    assertEquals(0, rowCount())
  }
}
