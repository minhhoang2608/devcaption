package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.ui.semantics.SemanticsPropertiesAndroid
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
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

  @Test
  fun content_hasDesign14dpInset_searchSits12dpBelowHeader() {
    show()
    val root = rule.onRoot().getUnclippedBoundsInRoot()
    val header = rule.onNodeWithTag("transcript_header").getUnclippedBoundsInRoot()
    val search = rule.onNodeWithTag("transcript_search").getUnclippedBoundsInRoot()
    assertEquals(14.dp, header.left - root.left)
    assertEquals(14.dp, search.left - root.left)
    assertEquals(14.dp, root.right - search.right)
    assertEquals(12.dp, search.top - header.bottom)
    val segment =
      rule
        .onNodeWithTag("transcript_segment_${data.segments.first().id}")
        .getUnclippedBoundsInRoot()
    assertEquals(14.dp, segment.left - root.left)
  }

  @Test
  fun segments_haveSpeakerColourBarLikeLive() {
    show()
    for (seg in data.segments.take(2)) {
      val row = rule.onNodeWithTag("transcript_segment_${seg.id}").getUnclippedBoundsInRoot()
      val bar = rule.onNodeWithTag("transcript_bar_${seg.id}", useUnmergedTree = true)
      bar.assertWidthIsEqualTo(4.dp)
      val b = bar.getUnclippedBoundsInRoot()
      assertEquals(row.left, b.left)
      assertEquals(row.top, b.top)
      assertEquals(row.bottom, b.bottom)
    }
    val name =
      rule
        .onNode(
          hasText("Người 1", substring = true) and
            hasAnyAncestor(hasTestTag("transcript_segment_${data.segments.first().id}")),
          useUnmergedTree = true,
        )
        .getUnclippedBoundsInRoot()
    val first = rule.onNodeWithTag("transcript_segment_${data.segments.first().id}")
    assertEquals(14.dp, name.left - first.getUnclippedBoundsInRoot().left)
  }
}
