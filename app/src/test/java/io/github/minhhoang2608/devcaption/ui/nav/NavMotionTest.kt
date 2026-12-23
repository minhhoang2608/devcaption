package io.github.minhhoang2608.devcaption.ui.nav

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.Motion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NavMotionTest {
  @get:Rule val rule = createComposeRule()

  private fun show(motion: Motion) {
    rule.setContent {
      DevCaptionTheme {
        CompositionLocalProvider(LocalMotion provides motion) {
          DevCaptionAppShell(
            keyStore =
              InMemoryKeyStore(
                mapOf(KeyService.OPENROUTER to "sk-or-1234", KeyService.DEEPGRAM to "dg-key-1234")
              ),
            historyRepository = FakeHistoryRepository(),
            sessionRepository = FakeSessionRepository(),
          )
        }
      }
    }
    rule.waitForIdle()
    rule.mainClock.autoAdvance = false
  }

  private fun exists(tag: String) = rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

  /** Milliseconds of animation clock until the old screen is gone. */
  private fun timeUntilGone(oldScreen: String): Long {
    val start = rule.mainClock.currentTime
    while (exists(oldScreen) && rule.mainClock.currentTime - start < 2_000) {
      rule.mainClock.advanceTimeByFrame()
    }
    return rule.mainClock.currentTime - start
  }

  @Test
  fun navMove_betweenTabs_isATabSwitch_alsoWhenPopped() {
    val a = TopLevelTab.History.route
    val b = TopLevelTab.Translate.route
    assertEquals(NavMove.TabSwitch, navMove(a, b, pop = false))
    assertEquals(NavMove.TabSwitch, navMove(a, b, pop = true))
  }

  @Test
  fun navMove_subScreens_openAndBack() {
    listOf(SETTINGS_ROUTE, IMAGE_ROUTE, TRANSCRIPT_ROUTE).forEach { sub ->
      val tab = TopLevelTab.History.route
      assertEquals(NavMove.OpenSubScreen, navMove(tab, sub, pop = false))
      assertEquals(NavMove.Back, navMove(sub, tab, pop = true))
    }
    assertEquals(NavMove.OpenSubScreen, navMove(SETTINGS_ROUTE, STATS_ROUTE, pop = false))
    assertEquals(NavMove.Back, navMove(STATS_ROUTE, SETTINGS_ROUTE, pop = true))
  }

  @Test
  fun durations_matchTheDesign() {
    assertEquals(160, NavMove.TabSwitch.durationMs)
    assertEquals(240, NavMove.OpenSubScreen.durationMs)
    assertEquals(180, NavMove.Back.durationMs)
  }

  @Test
  fun transitions_areNoneWhenOff() {
    val on = Motion(enabled = true)
    NavMove.entries.forEach { move ->
      assertNotEquals(EnterTransition.None, navEnter(move, on, 28))
      assertNotEquals(ExitTransition.None, navExit(move, on, 28))
      assertEquals(EnterTransition.None, navEnter(move, Motion(enabled = false), 28))
      assertEquals(ExitTransition.None, navExit(move, Motion(enabled = false), 28))
    }
  }

  @Test
  fun openSubScreen_andBack_takeTheirTime() {
    show(Motion(enabled = true))
    rule.onNodeWithTag("action_settings").performClick()
    val open = timeUntilGone("screen_translate")
    assertTrue("open took $open ms", open in 240..360)
    rule.onNodeWithTag("screen_settings").assertIsDisplayed()
    rule.onNodeWithTag("action_back").performClick()
    val back = timeUntilGone("screen_settings")
    assertTrue("back took $back ms", back in 180..300)
    rule.onNodeWithTag("screen_translate").assertIsDisplayed()
  }

  @Test
  fun subScreen_startsToTheRight_andEndsInPlace() {
    show(Motion(enabled = true))
    rule.onNodeWithTag("action_settings").performClick()
    val lefts = mutableListOf<Float>()
    repeat(40) {
      rule.mainClock.advanceTimeByFrame()
      if (exists("screen_settings"))
        lefts += rule.onNodeWithTag("screen_settings").fetchSemanticsNode().positionInRoot.x
    }
    val slide = with(rule.density) { 28f * density }
    assertTrue("first left ${lefts.first()}", lefts.first() > 0f && lefts.first() <= slide)
    assertEquals(0f, lefts.last(), 0.5f)
  }

  @Test
  fun tapDuringATabSwitch_isNotLost() {
    show(Motion(enabled = true))
    rule.onNodeWithTag("tab_history").performClick()
    repeat(3) { rule.mainClock.advanceTimeByFrame() }
    assertTrue(exists("screen_translate"))
    rule.onNodeWithTag("tab_glossary").performClick()
    rule.mainClock.advanceTimeBy(1_000)
    rule.onNodeWithTag("screen_glossary").assertIsDisplayed()
    assertFalse(exists("screen_history"))
    assertFalse(exists("screen_translate"))
  }

  @Test
  fun animationsOff_theNewScreenIsThereAtOnce() {
    show(Motion(enabled = false))
    rule.onNodeWithTag("tab_glossary").performClick()
    val tab = timeUntilGone("screen_translate")
    assertTrue("tab switch took $tab ms", tab <= 80)
    rule.onNodeWithTag("action_settings").performClick()
    val open = timeUntilGone("screen_glossary")
    assertTrue("open took $open ms", open <= 80)
    rule.onNodeWithTag("screen_settings").assertIsDisplayed()
  }

  private fun left(tag: String) = rule.onNodeWithTag(tag).fetchSemanticsNode().positionInRoot.x

  private fun top(tag: String) = rule.onNodeWithTag(tag).fetchSemanticsNode().positionInRoot.y

  /** The positions of [tag] in every frame of the next second in which it exists. */
  private fun <T> track(tag: String, read: (String) -> T): List<T> = buildList {
    repeat(60) {
      rule.mainClock.advanceTimeByFrame()
      if (exists(tag)) add(read(tag))
    }
  }

  @Test
  fun back_slidesTheSubScreenToTheRight() {
    show(Motion(enabled = true))
    rule.onNodeWithTag("action_settings").performClick()
    rule.mainClock.advanceTimeBy(1_000)
    rule.onNodeWithTag("action_back").performClick()
    val lefts = track("screen_settings", ::left)
    assertTrue("$lefts", lefts.last() > lefts.first() && lefts.last() <= 28f * rule.density.density)
    assertEquals(lefts.sorted(), lefts)
  }

  @Test
  fun tabSwitch_doesNotMoveTheContent() {
    show(Motion(enabled = true))
    rule.onNodeWithTag("tab_history").performClick()
    assertEquals(setOf(0f), track("screen_history", ::left).toSet())
  }

  @Test
  fun openingATranscript_leavesTheOldScreenWhereItWas() {
    show(Motion(enabled = true))
    // The clock runs until the sessions are loaded.
    rule.mainClock.autoAdvance = true
    rule.onNodeWithTag("tab_history").performClick()
    rule.onNodeWithTag("history_tab_sessions").performClick()
    rule.waitUntil(5_000) { exists("session_item_1") }
    rule.waitForIdle()
    rule.mainClock.autoAdvance = false
    val before = top("screen_history")
    rule.onNodeWithTag("session_item_1").performClick()
    val tops = track("screen_history", ::top)
    assertTrue("the old screen left at once", tops.size > 5)
    assertEquals(setOf(before), tops.toSet())
  }

  @Test
  fun tabPill_slidesFor260Ms() {
    show(Motion(enabled = true))
    val from = left("tab_translate")
    val to = left("tab_glossary")
    assertEquals(from, left("tab_pill"), 1f)
    rule.onNodeWithTag("tab_glossary").performClick()
    val pill = track("tab_pill", ::left)
    val moving = pill.filter { it > from + 1f && it < to - 1f }
    // 260 ms are about 16 frames; the last ones are within a pixel of the target. 160 ms are 10.
    assertTrue("${moving.size} frames: $pill", moving.size in 11..17)
    assertEquals(to, pill.last(), 1f)
  }

  @Test
  fun animationsOff_thePillIsThereAtOnce() {
    show(Motion(enabled = false))
    val from = left("tab_translate")
    val to = left("tab_glossary")
    rule.onNodeWithTag("tab_glossary").performClick()
    val pill = track("tab_pill", ::left)
    assertEquals("$pill", emptyList<Float>(), pill.filter { it > from + 1f && it < to - 1f })
    assertEquals(to, pill.last(), 1f)
  }
}
