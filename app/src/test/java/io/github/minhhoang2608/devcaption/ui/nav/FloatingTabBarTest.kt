package io.github.minhhoang2608.devcaption.ui.nav

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FloatingTabBarTest {
  @get:Rule val rule = createComposeRule()

  private val clicked = mutableListOf<TopLevelTab>()

  private fun show(initial: TopLevelTab = TopLevelTab.Translate) {
    var selected by mutableStateOf(initial)
    rule.setContent {
      DevCaptionTheme {
        FloatingTabBar(
          selected = selected,
          onSelect = {
            clicked += it
            selected = it
          },
        )
      }
    }
  }

  @Test
  fun onlyTheCurrentTabIsSelected() {
    show(TopLevelTab.History)
    TopLevelTab.entries.forEach {
      val node = rule.onNodeWithTag(it.testTag)
      if (it == TopLevelTab.History) node.assertIsSelected() else node.assertIsNotSelected()
    }
  }

  @Test
  fun clickingATab_reportsItAndMovesSelection() {
    show()
    TopLevelTab.entries.forEach { tab ->
      rule.onNodeWithTag(tab.testTag).performClick()
      rule.onNodeWithTag(tab.testTag).assertIsSelected()
      TopLevelTab.entries
        .filter { it != tab }
        .forEach { rule.onNodeWithTag(it.testTag).assertIsNotSelected() }
    }
    assertEquals(TopLevelTab.entries.toList(), clicked)
  }

  @Test
  fun everyTab_meetsMinimumTouchHeight() {
    show()
    TopLevelTab.entries.forEach { rule.onNodeWithTag(it.testTag).assertHeightIsAtLeast(48.dp) }
  }
}
