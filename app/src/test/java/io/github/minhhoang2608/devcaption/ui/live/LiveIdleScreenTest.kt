package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.ReadinessFix
import io.github.minhhoang2608.devcaption.domain.ReadinessInput
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import io.github.minhhoang2608.devcaption.domain.readinessRows
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionScheme
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionScheme
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LiveIdleScreenTest {
  @get:Rule val rule = createComposeRule()

  private val hint = "Đặt điện thoại cạnh loa laptop. Phụ đề tiếng Việt hiện theo từng người nói."
  private val nothingReady =
    ReadinessInput(micGranted = false, savedKeys = emptySet(), remainingCalls = 0)
  private var starts = 0
  private val fixes = mutableListOf<ReadinessFix>()
  private val continued = mutableListOf<Long>()

  private fun millis(time: String) = Instant.parse(time).toEpochMilli()

  private fun session(startedAt: String = "2026-12-22T14:00:00Z") =
    SessionSummary(7, "Sprint review API", millis(startedAt), 47 * 60 + 20, 212, 9)

  private fun state(
    input: ReadinessInput = ReadinessInput(),
    latest: SessionSummary? = session(),
    remaining: Int? = 961,
  ) =
    LiveUiState(
      readiness = readinessRows(input),
      latestSession = latest,
      remainingLlmCalls = remaining,
      nowMillis = millis("2026-12-23T09:00:00Z"),
    )

  private fun show(
    ui: () -> LiveUiState = { state() },
    dark: Boolean = false,
    fontScale: Float = 1f,
  ) =
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
        DevCaptionTheme(darkTheme = dark) {
          LiveIdleScreen(
            ui(),
            onStart = { starts++ },
            onFix = { fixes += it },
            onContinue = { continued += it },
            zone = ZoneOffset.UTC,
          )
        }
      }
    }

  private fun SemanticsNodeInteraction.isButton() =
    assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
      .assertHasClickAction()

  @Test
  fun start_isOneNamedButton_withTheHint_andNoNewSessionButton() {
    show()
    rule.onNodeWithText(hint).assertIsDisplayed()
    rule.onNodeWithTag("live_start_stop").isButton().assertTextEquals("Bắt đầu nghe").performClick()
    assertEquals(1, starts)
    assertTrue(continued.isEmpty())
    rule.onNodeWithText("Phiên mới").assertDoesNotExist()
  }

  @Test
  fun readyRows_showTheirState_andAreNotButtons() {
    show()
    mapOf(
        "live_ready_mic" to listOf("Micro", "Đã cấp quyền"),
        "live_ready_speech" to listOf("Deepgram", "Sẵn sàng"),
        "live_ready_translate" to listOf("Dịch online", "Còn 961 lượt"),
      )
      .forEach { (tag, texts) ->
        val row = rule.onNodeWithTag(tag).performScrollTo().assertHasNoClickAction()
        texts.forEach { row.assertTextContains(it) }
      }
  }

  @Test
  fun translateRow_withoutACount_saysReady() {
    show({ state(remaining = null) })
    rule.onNodeWithTag("live_ready_translate").assertTextContains("Sẵn sàng")
  }

  @Test
  fun rowsThatAreNotReady_showTheReason_andOpenTheirFix() {
    show({ state(nothingReady) })
    mapOf(
        "live_ready_mic" to "Cần quyền micro",
        "live_ready_speech" to "Chưa có key",
        "live_ready_translate" to "Chưa có key",
      )
      .forEach { (tag, reason) ->
        rule
          .onNodeWithTag(tag)
          .performScrollTo()
          .isButton()
          .assertTextContains(reason)
          .performClick()
      }
    assertEquals(
      listOf(
        ReadinessFix.MicPermission,
        ReadinessFix.KeyScreen(KeyService.DEEPGRAM),
        ReadinessFix.KeyScreen(KeyService.OPENROUTER),
      ),
      fixes,
    )
    assertEquals(0, starts)
  }

  @Test
  fun dailyCapReached_isTheReasonOfTheTranslateRow() {
    show({ state(ReadinessInput(remainingCalls = 0), remaining = 0) })
    rule.onNodeWithTag("live_ready_translate").assertTextContains("Đã hết lượt dịch hôm nay")
  }

  @Test
  fun sonioxOnly_namesTheSpeechRowSoniox() {
    val source = mutableStateOf(SpeechSource.SONIOX)
    show({ state(ReadinessInput(speechSource = source.value)) })
    rule.onNodeWithTag("live_ready_speech").assertTextContains("Soniox")
    rule.onNodeWithText("Deepgram").assertDoesNotExist()
    source.value = SpeechSource.AUTO
    rule.onNodeWithTag("live_ready_speech").assertTextContains("Deepgram")
    rule.onNodeWithText("Soniox").assertDoesNotExist()
  }

  @Test
  fun latestSession_showsNameTimeAndDuration_andContinues() {
    show()
    rule.onNodeWithText("Phiên gần nhất").performScrollTo().assertIsDisplayed()
    rule.onNodeWithText("Sprint review API").performScrollTo().assertIsDisplayed()
    rule.onNodeWithText("Hôm qua, 14:00 · 47 phút").assertExists()
    rule
      .onNodeWithTag("live_continue")
      .performScrollTo()
      .isButton()
      .assertTextEquals("Nghe tiếp")
      .performClick()
    assertEquals(listOf(7L), continued)
    assertEquals(0, starts)
  }

  @Test
  fun latestSession_showsSecondsUnderAMinute() {
    show({ state(latest = session().copy(durationSec = 45)) })
    rule.onNodeWithText("Hôm qua, 14:00 · 45 giây").assertExists()
    rule.onAllNodesWithText("0 phút", substring = true).assertCountEquals(0)
  }

  @Test
  fun latestSession_showsTwelveMinutesFor750Seconds() {
    show({ state(latest = session().copy(durationSec = 750)) })
    rule.onNodeWithText("Hôm qua, 14:00 · 12 phút").assertExists()
  }

  @Test
  fun latestSession_hiddenWithoutSessions() {
    show({ state(latest = null) })
    rule.onNodeWithTag("live_ready_mic").assertExists()
    rule.onNodeWithText("Phiên gần nhất").assertDoesNotExist()
    rule.onNodeWithTag("live_latest").assertDoesNotExist()
    rule.onNodeWithTag("live_continue").assertDoesNotExist()
  }

  @Test
  fun latestSession_dayLabels() {
    val startedAt = mutableStateOf("2026-12-23T08:05:00Z")
    show({ state(latest = session(startedAt.value)) })
    listOf(
        "2026-12-23T08:05:00Z" to "Hôm nay, 08:05 · 47 phút",
        "2026-12-22T23:59:00Z" to "Hôm qua, 23:59 · 47 phút",
        "2026-12-21T09:30:00Z" to "21/12, 09:30 · 47 phút",
        "2025-12-31T09:30:00Z" to "31/12/2025, 09:30 · 47 phút",
      )
      .forEach { (start, text) ->
        startedAt.value = start
        rule.onNodeWithText(text).assertExists()
      }
  }

  @Test
  fun touchTargets_followTheDesign() {
    show({ state(nothingReady) })
    // The density is 1 here, so pixels are dp.
    val circle =
      rule.onNodeWithTag("live_start_circle", useUnmergedTree = true).fetchSemanticsNode().size
    assertEquals(120, circle.width)
    assertEquals(120, circle.height)
    listOf("live_ready_mic", "live_ready_speech", "live_ready_translate", "live_continue").forEach {
      val size = rule.onNodeWithTag(it).fetchSemanticsNode().size
      assertTrue("$it is ${size.width} x ${size.height}", size.width >= 48 && size.height >= 48)
    }
  }

  private fun SemanticsNodeInteraction.layout(): TextLayoutResult {
    val out = mutableListOf<TextLayoutResult>()
    fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(out)
    return out.single()
  }

  private fun colourOf(text: String): Color =
    rule.onNodeWithText(text, useUnmergedTree = true).layout().layoutInput.style.color

  @Test fun lightMode_usesTheTokens() = checkColours(dark = false)

  @Test fun darkMode_usesTheTokens() = checkColours(dark = true)

  /** ContrastTest proves that these token pairs reach 4.5:1. */
  private fun checkColours(dark: Boolean) {
    show(dark = dark)
    val scheme = if (dark) darkDevCaptionScheme() else lightDevCaptionScheme()
    listOf("Bắt đầu nghe", "Micro", "Phiên gần nhất", "Sprint review API").forEach {
      assertEquals(it, scheme.onSurface, colourOf(it))
    }
    listOf(hint, "Đã cấp quyền", "Còn 961 lượt", "Hôm qua, 14:00 · 47 phút").forEach {
      assertEquals(it, scheme.onSurfaceVariant, colourOf(it))
    }
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun doubleFont_cutsNoText_andScrollsToTheEnd() {
    show({ state(nothingReady) }, fontScale = 2f)
    val texts =
      rule
        .onAllNodes(
          SemanticsMatcher("has a text layout") {
            it.config.getOrNull(SemanticsActions.GetTextLayoutResult) != null
          },
          useUnmergedTree = true,
        )
        .fetchSemanticsNodes()
    assertTrue(texts.size >= 10)
    texts.forEach { node ->
      val out = mutableListOf<TextLayoutResult>()
      node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(out)
      val text = node.config[SemanticsProperties.Text].joinToString()
      // hasVisualOverflow is no use here: the paragraph of this layout is as wide as the space it
      // was offered, so the flag is set for every text shorter than its line.
      val layout = out.single()
      val paragraph = layout.multiParagraph
      assertFalse("$text loses lines", paragraph.didExceedMaxLines)
      assertTrue("$text height", paragraph.height <= layout.size.height + 1f)
      assertTrue("$text longest word", paragraph.minIntrinsicWidth <= layout.size.width + 1f)
    }
    rule.onNodeWithTag("live_continue").performScrollTo().assertIsDisplayed().performClick()
    assertEquals(listOf(7L), continued)
    rule.onNodeWithTag("live_start_stop").performScrollTo().performClick()
    assertEquals(1, starts)
  }
}
