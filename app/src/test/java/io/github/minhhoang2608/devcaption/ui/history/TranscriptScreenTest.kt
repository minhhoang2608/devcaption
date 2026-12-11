package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.ui.semantics.SemanticsPropertiesAndroid
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TranscriptScreenTest {
  @get:Rule val rule = createComposeRule()

  private val calls = mutableListOf<String>()
  private val data = FakeSessionRepository.FIXTURE
  private var state =
    TranscriptUiState(
      loading = false,
      summary =
        data.sessions.first().let {
          io.github.minhhoang2608.devcaption.domain.SessionSummary(
            it.id,
            it.title,
            it.startedAtMillis,
            it.durationSec,
            0,
            0,
          )
        },
      segments = data.segments,
    )

  private fun show() =
    rule.setContent {
      DevCaptionTheme {
        TranscriptScreen(
          state = state,
          onQueryChange = { calls += "q:$it" },
          onExport = { calls += "export:${it.ext}" },
          onBack = { calls += "back" },
          zone = ZoneId.of("Asia/Ho_Chi_Minh"),
        )
      }
    }

  @Test
  fun rendersHeaderAndSegments() {
    show()
    rule.onNodeWithText("01/12/2026 09:00", substring = true).assertIsDisplayed()
    rule.onNodeWithText("Người 1", substring = true).assertIsDisplayed()
    rule.onNodeWithText("00:08", substring = true).assertIsDisplayed()
    rule.onNodeWithText("Chúng ta triển khai lên staging vào thứ Sáu.").assertIsDisplayed()
    rule.onNodeWithText("We deploy to staging on Friday.").assertIsDisplayed()
  }

  @Test
  fun exportMenuExportsResourceId() {
    show()
    rule.onNodeWithTag("transcript_export").performClick()
    rule
      .onNodeWithTag("transcript_export_txt", useUnmergedTree = true)
      .assert(
        hasAnyAncestor(
          SemanticsMatcher.expectValue(SemanticsPropertiesAndroid.TestTagsAsResourceId, true)
        ) or SemanticsMatcher.expectValue(SemanticsPropertiesAndroid.TestTagsAsResourceId, true)
      )
  }

  @Test
  fun exportMenuForwardsFormat() {
    show()
    rule.onNodeWithTag("transcript_export").performClick()
    rule.onNodeWithTag("transcript_export_txt").assertIsDisplayed()
    rule.onNodeWithTag("transcript_export_md").performClick()
    assertEquals(listOf("export:md"), calls)
  }

  @Test
  fun backAndSearch() {
    show()
    rule.onNodeWithTag("action_back").performClick()
    assertEquals(listOf("back"), calls)
  }

  @Test
  fun showsCustomAndToiSpeakerNames() {
    state = state.copy(speakerNames = mapOf(0 to "Sarah", 1 to "Tôi"))
    show()
    rule.onNodeWithText("Sarah", substring = true).assertIsDisplayed()
    rule.onNodeWithText("Người 1", substring = true).assertDoesNotExist()
    rule
      .onNodeWithTag("transcript_segment_1")
      .assert(hasAnyDescendant(hasText("Sarah", substring = true)))
    rule
      .onNodeWithTag("transcript_segment_2")
      .assert(hasAnyDescendant(hasText("Tôi", substring = true)))
  }
}
