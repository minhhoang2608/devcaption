package io.github.minhhoang2608.devcaption.ui.a11y

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.GlossaryEntry
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.PackState
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.UsageToday
import io.github.minhhoang2608.devcaption.ui.glossary.GlossaryScreen
import io.github.minhhoang2608.devcaption.ui.glossary.GlossaryUiState
import io.github.minhhoang2608.devcaption.ui.history.HistoryScreen
import io.github.minhhoang2608.devcaption.ui.history.HistoryTab
import io.github.minhhoang2608.devcaption.ui.history.HistoryUiState
import io.github.minhhoang2608.devcaption.ui.history.SessionList
import io.github.minhhoang2608.devcaption.ui.history.SessionsUiState
import io.github.minhhoang2608.devcaption.ui.history.TranscriptScreen
import io.github.minhhoang2608.devcaption.ui.history.TranscriptUiState
import io.github.minhhoang2608.devcaption.ui.live.LiveScreen
import io.github.minhhoang2608.devcaption.ui.live.LiveUiState
import io.github.minhhoang2608.devcaption.ui.settings.CheckUi
import io.github.minhhoang2608.devcaption.ui.settings.KeySectionState
import io.github.minhhoang2608.devcaption.ui.settings.PrefsState
import io.github.minhhoang2608.devcaption.ui.settings.SETTINGS_KEY_SERVICES
import io.github.minhhoang2608.devcaption.ui.settings.SettingsScreen
import io.github.minhhoang2608.devcaption.ui.settings.SettingsUiState
import io.github.minhhoang2608.devcaption.ui.translate.TranslateErrorKind
import io.github.minhhoang2608.devcaption.ui.translate.TranslateScreen
import io.github.minhhoang2608.devcaption.ui.translate.TranslateUiState

/** Dịch with a result, the error bar and its action, and the usage bar. */
@Composable
internal fun BusyTranslate() =
  TranslateScreen(
    TranslateUiState(
      input = "Deploy failed on staging.",
      result = "Triển khai thất bại trên staging.",
      source = TranslationSource.OPENROUTER,
      usage = UsageToday(3, 997),
      error = TranslateErrorKind.PACK_MISSING,
      historyId = 1,
    ),
    SnackbarHostState(),
    {},
    {},
    {},
    {},
    {},
    {},
    {},
  )

/** Trực tiếp while listening, with one caption and "Tôi đang nói" held. */
@Composable
internal fun BusyLive() =
  LiveScreen(
    LiveUiState(
      listen = ListenState.Listening,
      captions = listOf(Caption(1, 0, "Hello.", "Xin chào.", CaptionSource.Online, false)),
      remainingLlmCalls = 12,
      selfSpeaking = true,
    ),
    {},
    {},
    {},
  )

@Composable
internal fun BusyHistory() =
  HistoryScreen(
    HistoryUiState(
      items =
        listOf(
          HistoryItem(1, "Deploy", "Triển khai", Direction.EN_VI, "LLM", true, 1_700_000_000_000),
          HistoryItem(2, "Bản dựng", "Build", Direction.VI_EN, "LLM", false, 1_700_000_000_000),
        )
    ),
    {},
    {},
    { _, _ -> },
    {},
  )

private val sprint =
  SessionSummary(1, "Sprint planning", FakeSessionRepository.FIXTURE_START_MILLIS, 1500, 1, 1)

@Composable
internal fun BusySessions() =
  HistoryScreen(
    HistoryUiState(),
    {},
    {},
    { _, _ -> },
    {},
    selectedTab = HistoryTab.Sessions,
    sessionsContent = {
      SessionList(SessionsUiState(sessions = listOf(sprint)), {}, { _, _ -> }, {})
    },
  )

@Composable
internal fun BusyTranscript() =
  TranscriptScreen(
    TranscriptUiState(
      loading = false,
      summary = sprint,
      segments = FakeSessionRepository.FIXTURE.segments,
    ),
    {},
    {},
    {},
  )

@Composable
internal fun BusyGlossary() =
  GlossaryScreen(
    GlossaryUiState(
      entries =
        listOf(
          GlossaryEntry(1, "deploy", "triển khai", true, "động từ"),
          GlossaryEntry(2, "build", "bản dựng", false),
        ),
      totalCount = 2,
    ),
    SnackbarHostState(),
    {},
  )

/** Cài đặt with saved keys, several models, free lists and a downloaded offline pack. */
@Composable
internal fun BusySettings() =
  SettingsScreen(
    SettingsUiState(
      keys =
        SETTINGS_KEY_SERVICES.associateWith {
          KeySectionState(input = "sk-new", masked = "sk-…abcd", result = CheckUi.Valid)
        },
      prefs =
        PrefsState(
          selectedModels = listOf("a/one:free", "b/two:free", "c/three:free"),
          catalogModels = listOf("d/four:free"),
          modelIdInput = "e/five",
          dailyCapInput = "1.000",
          latencyCopiedLines = 3,
          pack = PackState.Downloaded,
          visionAi = true,
          visionModel = "v/one:free",
          visionBackupModel = "v/two:free",
          visionCatalog = listOf("v/three:free"),
        ),
    ),
    { _, _ -> },
    {},
    {},
  )
