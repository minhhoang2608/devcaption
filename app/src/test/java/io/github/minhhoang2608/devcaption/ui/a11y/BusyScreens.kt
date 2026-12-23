package io.github.minhhoang2608.devcaption.ui.a11y

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.GlossaryEntry
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStatus
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.ModelListKind
import io.github.minhhoang2608.devcaption.domain.PackState
import io.github.minhhoang2608.devcaption.domain.ReadinessFix
import io.github.minhhoang2608.devcaption.domain.ReadinessKind
import io.github.minhhoang2608.devcaption.domain.ReadinessReason
import io.github.minhhoang2608.devcaption.domain.ReadinessRow
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import io.github.minhhoang2608.devcaption.domain.SpeakerInfo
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
import io.github.minhhoang2608.devcaption.ui.keys.KeyEntryScreen
import io.github.minhhoang2608.devcaption.ui.live.LiveScreen
import io.github.minhhoang2608.devcaption.ui.live.LiveUiState
import io.github.minhhoang2608.devcaption.ui.settings.KeySectionState
import io.github.minhhoang2608.devcaption.ui.settings.KeySheetContent
import io.github.minhhoang2608.devcaption.ui.settings.ModelAddSheetContent
import io.github.minhhoang2608.devcaption.ui.settings.ModelListScreen
import io.github.minhhoang2608.devcaption.ui.settings.OfflinePackScreen
import io.github.minhhoang2608.devcaption.ui.settings.PrefsActions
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

/** Dịch before typing, with one saved translation in "Dịch gần đây". */
@Composable
internal fun EmptyTranslate() =
  TranslateScreen(
    TranslateUiState(
      recent = listOf(HistoryItem(1, "Deploy", "Triển khai", Direction.EN_VI, "LLM", true, START))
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

/** Trực tiếp before listening, with two rows to fix and the latest session. */
@Composable
internal fun BusyLiveIdle() =
  LiveScreen(
    LiveUiState(
      readiness =
        listOf(
          ReadinessRow(
            ReadinessKind.MIC,
            false,
            ReadinessReason.MIC_PERMISSION_MISSING,
            ReadinessFix.MicPermission,
            null,
          ),
          ReadinessRow(
            ReadinessKind.SPEECH,
            false,
            ReadinessReason.KEY_MISSING,
            ReadinessFix.KeyScreen(KeyService.DEEPGRAM),
            KeyService.DEEPGRAM,
          ),
          ReadinessRow(ReadinessKind.TRANSLATE, true, null, null, KeyService.OPENROUTER),
        ),
      remainingLlmCalls = 961,
      latestSession = sprint,
      nowMillis = sprint.startedAtMillis,
    ),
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

/**
 * Trực tiếp with older sentences above the newest one. Two of them are from the same speaker. They
 * must fit on the screen, because the list goes back to its end after a scroll that is not a drag.
 */
@Composable
internal fun BusyLiveCaptions() =
  LiveScreen(
    LiveUiState(
      listen = ListenState.Listening,
      elapsedSeconds = 3725,
      captions =
        listOf(
          Caption(1, 0, "Hello.", "Xin chào.", CaptionSource.Online, false),
          Caption(2, 1, "Any news?", "Có gì mới?", CaptionSource.Offline, false),
          Caption(3, 0, "It works.", "Chạy rồi.", CaptionSource.Online, false),
        ),
      speakers = mapOf(1 to SpeakerInfo("Minh")),
      remainingLlmCalls = 12,
    ),
    {},
    {},
    {},
  )

/** The page that asks for a missing key, after a check that failed. */
@Composable
internal fun BusyKeyEntry(service: KeyService) =
  KeyEntryScreen(service, "sk-new", {}, {}, error = "API key không hợp lệ")

private const val START = 1_700_000_000_000

@Composable
internal fun BusyHistory() =
  HistoryScreen(
    HistoryUiState(
      items =
        listOf(
          HistoryItem(1, "Deploy", "Triển khai", Direction.EN_VI, "LLM", true, START),
          HistoryItem(2, "Bản dựng", "Build", Direction.VI_EN, "LLM", false, START),
        ),
      nowMillis = START,
    ),
    {},
    {},
    { _, _ -> },
    {},
    {},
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
    {},
    {},
    selectedTab = HistoryTab.Sessions,
    sessionsContent = { SessionList(SessionsUiState(sessions = listOf(sprint)), {}, {}) },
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
    {},
  )

@Composable
internal fun BusyGlossary(csvSheetOpen: Boolean = false) =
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
    csvSheetOpen = csvSheetOpen,
  )

private val prefs =
  PrefsState(
    selectedModels = listOf("a/one:free", "b/two:free", "c/three:free"),
    catalogModels = listOf("d/four:free"),
    modelIdInput = "e/five",
    dailyCapInput = "1.000",
    showLatency = true,
    latencyCopiedLines = 3,
    pack = PackState.Downloaded,
    visionAi = true,
    visionModel = "v/one:free",
    visionBackupModel = "v/two:free",
    visionCatalog = listOf("v/three:free"),
  )

private val savedKey =
  KeySectionState(input = "sk-new", masked = "sk-…abcd", status = KeyStatus.VALID)

/** Cài đặt with saved keys. [openSettingsEditors] opens the two rows that hide an editor. */
@Composable
internal fun BusySettings() =
  SettingsScreen(
    SettingsUiState(
      keys = SETTINGS_KEY_SERVICES.associateWith { savedKey },
      prefs = prefs,
      callsToday = 3,
      versionLine = "DevCaption 1.0.0-rc.7 (8)",
    ),
    { _, _ -> },
    {},
    {},
  )

internal fun ComposeTestRule.openSettingsEditors() =
  listOf("settings_daily_cap", "settings_speech_source").forEach {
    onNodeWithTag(it).performScrollTo().performClick()
  }

@Composable
internal fun BusyModels(kind: ModelListKind) = ModelListScreen(kind, prefs, PrefsActions())

// The content of a sheet without its window, which would ignore an overridden LocalDensity.
@Composable
internal fun BusyKeySheet() =
  KeySheetContent(KeyService.OPENROUTER, savedKey, {}, onSave = {}, onCheck = {})

@Composable
internal fun BusyModelSheet() = ModelAddSheetContent(ModelListKind.TRANSLATE, prefs, PrefsActions())

@Composable internal fun BusyPack(pack: PackState) = OfflinePackScreen(pack, PrefsActions())
