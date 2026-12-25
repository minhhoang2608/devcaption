package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import io.github.minhhoang2608.devcaption.domain.SessionSummaryState
import io.github.minhhoang2608.devcaption.domain.SummaryFailure
import io.github.minhhoang2608.devcaption.domain.SummaryFixtures
import io.github.minhhoang2608.devcaption.domain.SummaryStatus
import io.github.minhhoang2608.devcaption.ui.live.SavedSessionContent
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w320dp-h640dp")
class SummaryUiTest {
  @get:Rule val rule = createComposeRule()

  private val session = SessionSummary(7, "Sprint review API", 0, 600, 10, 1, speakerCount = 2)
  private val data = FakeSessionRepository.FIXTURE
  private var retries = 0
  private var continued = 0
  private var opened = 0

  private fun ready(text: String) = SessionSummaryState(text, SummaryStatus.READY, null, 1L)

  private fun failed(reason: SummaryFailure, text: String? = null) =
    SessionSummaryState(text, SummaryStatus.FAILED, reason, 1L)

  private fun str(id: Int) =
    ApplicationProvider.getApplicationContext<android.content.Context>().getString(id)

  private var sheet by mutableStateOf<SessionSummaryState?>(null)

  private fun showSheet(height: Int = 640) =
    rule.setContent {
      DevCaptionTheme(darkTheme = false) {
        Column(Modifier.height(height.dp)) {
          SavedSessionContent(session, "", {}, {}, { continued++ }, { opened++ }, summary = sheet)
        }
      }
    }

  private var transcript by mutableStateOf(TranscriptUiState(loading = false))

  private fun showTranscript() =
    rule.setContent {
      DevCaptionTheme(darkTheme = false) {
        TranscriptScreen(transcript, {}, {}, {}, {}, onRetrySummary = { retries++ })
      }
    }

  private fun transcriptState(summary: SessionSummaryState) =
    TranscriptUiState(
      loading = false,
      summary = session,
      segments = data.segments,
      summaryState = summary,
    )

  @Test
  fun sheet_pending_showsLoading_andActionsWork() {
    sheet = SessionSummaryState(null, SummaryStatus.PENDING, null, 1L)
    showSheet()
    rule.onNodeWithTag("live_saved_summary_pending").assertIsDisplayed()
    rule.onNodeWithTag("live_saved_continue").assertIsEnabled().performClick()
    rule.onNodeWithTag("live_saved_open").assertIsEnabled().performClick()
    assertEquals(1, continued)
    assertEquals(1, opened)
  }

  @Test
  fun sheet_pendingBecomesReady_withoutReopening() {
    sheet = SessionSummaryState(null, SummaryStatus.PENDING, null, 1L)
    showSheet()
    rule.onNodeWithTag("live_saved_summary_text").assertDoesNotExist()
    sheet = ready("Cuộc họp bàn về API")
    rule.waitForIdle()
    rule.onNodeWithTag("live_saved_summary_pending").assertDoesNotExist()
    rule.onNodeWithTag("live_saved_summary_text").assertIsDisplayed()
  }

  @Test
  fun liveSavedSummaryText_tagCarriesTheSummaryText() {
    sheet = ready("Cuộc họp chốt kế hoạch rollback")
    showSheet()
    rule
      .onNodeWithTag("live_saved_summary_text")
      .assertTextContains("kế hoạch rollback", substring = true)
  }

  @Test
  fun fencedCode_showsNoFenceLine_andHeadingIsBolderThanBody() {
    sheet = ready("**Các ý chính:**\nMở terminal\n```bash\n./gradlew x\n```")
    showSheet()
    rule.onNodeWithText("```", substring = true).assertDoesNotExist()
    rule.onNodeWithText("./gradlew x", substring = true).assertExists()
    fun weight(text: String): Int {
      val results = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
      rule
        .onNodeWithText(text, substring = true, useUnmergedTree = true)
        .fetchSemanticsNode()
        .config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult]
        .action
        ?.invoke(results)
      return results.first().layoutInput.style.fontWeight!!.weight
    }
    assertTrue(weight("Các ý chính") >= 700)
    assertEquals(400, weight("Mở terminal"))
  }

  @Test
  fun sheet_noneOrNull_showsNothing() {
    sheet = SessionSummaryState.NONE
    showSheet()
    rule.onNodeWithTag("live_saved_summary").assertDoesNotExist()
  }

  @Test
  fun sheet_longSummary_scrollsAndKeepsButtonsOnScreen() {
    sheet = ready((1..400).joinToString("\n") { "Dòng $it của tóm tắt" })
    showSheet()
    rule.onNodeWithTag("live_saved_continue").assertIsDisplayed()
    rule.onNodeWithTag("live_saved_open").assertIsDisplayed()
    rule.onNodeWithTag("live_saved_summary_text").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun sheet_failed_showsReason() {
    sheet = failed(SummaryFailure.NO_KEY)
    showSheet()
    rule.onNodeWithTag("live_saved_summary_failed").assertIsDisplayed()
  }

  @Test
  fun transcript_ready_showsSummaryText_noRetry() {
    transcript = transcriptState(ready("Tóm tắt họp"))
    showTranscript()
    rule.onNodeWithTag("transcript_summary").assertIsDisplayed()
    rule.onNodeWithTag("transcript_summary_text").assertIsDisplayed()
    rule.onNodeWithTag("transcript_summary_retry").assertDoesNotExist()
    assertEquals(0, retries)
  }

  @Test
  fun transcript_noneWithoutCaptions_hasNoSection() {
    transcript = transcriptState(SessionSummaryState.NONE).copy(hasCaptions = false)
    showTranscript()
    rule.onNodeWithTag("transcript_summary").assertDoesNotExist()
  }

  @Test
  fun transcript_noneWithCaptions_offersCreate() {
    transcript = transcriptState(SessionSummaryState.NONE).copy(hasCaptions = true)
    showTranscript()
    rule.onNodeWithTag("transcript_summary").assertIsDisplayed()
    rule.onNodeWithTag("transcript_summary_failed").assertDoesNotExist()
    rule.onNodeWithTag("transcript_summary_retry").assertDoesNotExist()
    rule.onNodeWithTag("transcript_summary_create").assert(hasText("Tạo tóm tắt")).performClick()
    assertEquals(1, retries)
  }

  @Test
  fun transcript_failed_hasRetryAndNoCreate() {
    transcript = transcriptState(failed(SummaryFailure.API_ERROR))
    showTranscript()
    rule.onNodeWithTag("transcript_summary_retry").assert(hasText("Thử lại"))
    rule.onNodeWithTag("transcript_summary_create").assertDoesNotExist()
  }

  @Test
  fun markdownSummaryShowsNoRawMarkers() {
    transcript =
      transcriptState(ready(SummaryFixtures.PHONE_REPLY.lines().take(4).joinToString("\n")))
    showTranscript()
    rule.onNodeWithText("Chủ đề cuộc họp:").assertIsDisplayed()
    rule.onNodeWithText("Mở terminal và chạy lệnh").assertIsDisplayed()
    rule.onAllNodes(hasText("**", substring = true)).assertCountEquals(0)
    rule.onAllNodes(hasText("*   ", substring = true)).assertCountEquals(0)
  }

  @Test
  fun transcript_everyFailure_showsItsReason_andRetryOncePerTap() {
    transcript = transcriptState(failed(SummaryFailure.NO_KEY))
    showTranscript()
    for (reason in SummaryFailure.entries) {
      retries = 0
      transcript = transcriptState(failed(reason))
      rule.waitForIdle()
      rule
        .onNodeWithTag("transcript_summary_failed")
        .assertIsDisplayed()
        .assert(hasText(str(reason.messageRes())))
      rule.onNodeWithTag("transcript_summary_retry").performClick()
      assertEquals(1, retries)
      rule.onNodeWithTag("transcript_summary_retry").performClick()
      assertEquals(2, retries)
    }
  }

  @Test
  fun transcript_failedWithOldText_keepsTheStoredTextOnly() {
    transcript = transcriptState(failed(SummaryFailure.PARTIAL, "Bản cũ"))
    showTranscript()
    rule.onNodeWithTag("transcript_summary_text").assert(hasText("Bản cũ"))
  }
}
