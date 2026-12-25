package io.github.minhhoang2608.devcaption

import android.content.Context
import io.github.minhhoang2608.devcaption.data.AndroidAppVersionInfo
import io.github.minhhoang2608.devcaption.data.RealEngines
import io.github.minhhoang2608.devcaption.data.RealKeyChecker
import io.github.minhhoang2608.devcaption.data.audio.AndroidMicPermission
import io.github.minhhoang2608.devcaption.data.audio.AudioRecordSource
import io.github.minhhoang2608.devcaption.data.audio.AudioSource
import io.github.minhhoang2608.devcaption.data.db.AppDatabase
import io.github.minhhoang2608.devcaption.data.db.RoomHistoryRepository
import io.github.minhhoang2608.devcaption.data.db.RoomSessionRepository
import io.github.minhhoang2608.devcaption.data.deepgram.DeepgramKeyChecker
import io.github.minhhoang2608.devcaption.data.deepgram.DeepgramSocket
import io.github.minhhoang2608.devcaption.data.fake.E2eImageScenario
import io.github.minhhoang2608.devcaption.data.fake.E2eSpeechScenario
import io.github.minhhoang2608.devcaption.data.fake.E2eSummaryScenario
import io.github.minhhoang2608.devcaption.data.fake.FakeAppVersionInfo
import io.github.minhhoang2608.devcaption.data.fake.FakeAudioSource
import io.github.minhhoang2608.devcaption.data.fake.FakeEngines
import io.github.minhhoang2608.devcaption.data.fake.FakeGlossaryFileIo
import io.github.minhhoang2608.devcaption.data.fake.FakeGlossaryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeImageSource
import io.github.minhhoang2608.devcaption.data.fake.FakeImageTranslator
import io.github.minhhoang2608.devcaption.data.fake.FakeKeyCheckHistory
import io.github.minhhoang2608.devcaption.data.fake.FakeKeyChecker
import io.github.minhhoang2608.devcaption.data.fake.FakeLiveTranslator
import io.github.minhhoang2608.devcaption.data.fake.FakeModelAvailability
import io.github.minhhoang2608.devcaption.data.fake.FakeModelCatalog
import io.github.minhhoang2608.devcaption.data.fake.FakeModelHealth
import io.github.minhhoang2608.devcaption.data.fake.FakeModelListManager
import io.github.minhhoang2608.devcaption.data.fake.FakeOfflinePackManager
import io.github.minhhoang2608.devcaption.data.fake.FakeOfflineTranslator
import io.github.minhhoang2608.devcaption.data.fake.FakeOverlayLoader
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeReadinessChecker
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionSummarizer
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSpeakerDirectory
import io.github.minhhoang2608.devcaption.data.fake.FakeTextRecognizer
import io.github.minhhoang2608.devcaption.data.fake.FakeTranslateEngine
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.data.fake.LayoutScenario
import io.github.minhhoang2608.devcaption.data.fake.seed
import io.github.minhhoang2608.devcaption.data.glossary.RoomGlossaryRepository
import io.github.minhhoang2608.devcaption.data.image.AndroidImageSource
import io.github.minhhoang2608.devcaption.data.image.LazyTextRecognizer
import io.github.minhhoang2608.devcaption.data.image.MlKitTextRecognizer
import io.github.minhhoang2608.devcaption.data.image.TempImageStore
import io.github.minhhoang2608.devcaption.data.live.AndroidLatencyLog
import io.github.minhhoang2608.devcaption.data.live.RealLiveSessionController
import io.github.minhhoang2608.devcaption.data.mlkit.AndroidWifiStatus
import io.github.minhhoang2608.devcaption.data.mlkit.MlKitOfflinePackManager
import io.github.minhhoang2608.devcaption.data.mlkit.MlKitOfflineTranslator
import io.github.minhhoang2608.devcaption.data.mlkit.MlKitTranslateEngine
import io.github.minhhoang2608.devcaption.data.mlkit.MlKitTranslateModelStore
import io.github.minhhoang2608.devcaption.data.notifications.AndroidNotificationPermission
import io.github.minhhoang2608.devcaption.data.openrouter.OpenRouterKeyChecker
import io.github.minhhoang2608.devcaption.data.openrouter.OpenRouterLayoutAnalyzer
import io.github.minhhoang2608.devcaption.data.openrouter.OpenRouterModelCatalog
import io.github.minhhoang2608.devcaption.data.openrouter.OpenRouterTranslateEngine
import io.github.minhhoang2608.devcaption.data.openrouter.openRouterClient
import io.github.minhhoang2608.devcaption.data.secure.AndroidKeyStore
import io.github.minhhoang2608.devcaption.data.secure.AndroidKeystoreCipher
import io.github.minhhoang2608.devcaption.data.settings.DataStoreKeyCheckHistory
import io.github.minhhoang2608.devcaption.data.settings.DataStoreModelAvailability
import io.github.minhhoang2608.devcaption.data.settings.DataStoreNotificationPromptStore
import io.github.minhhoang2608.devcaption.data.settings.DataStoreSeedFlag
import io.github.minhhoang2608.devcaption.data.settings.DataStoreSettingsRepository
import io.github.minhhoang2608.devcaption.data.settings.secureKeysDataStore
import io.github.minhhoang2608.devcaption.data.settings.settingsDataStore
import io.github.minhhoang2608.devcaption.data.soniox.SonioxKeyChecker
import io.github.minhhoang2608.devcaption.data.soniox.SonioxSpeechEngine
import io.github.minhhoang2608.devcaption.data.usage.RoomUsageCounter
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.AppVersionInfo
import io.github.minhhoang2608.devcaption.domain.EngineDraftTranslator
import io.github.minhhoang2608.devcaption.domain.Engines
import io.github.minhhoang2608.devcaption.domain.FallbackTranslateEngine
import io.github.minhhoang2608.devcaption.domain.GlossaryRepository
import io.github.minhhoang2608.devcaption.domain.GlossarySeeder
import io.github.minhhoang2608.devcaption.domain.HistoryRecordingTranslateEngine
import io.github.minhhoang2608.devcaption.domain.HistoryRepository
import io.github.minhhoang2608.devcaption.domain.ImageUploadPolicy
import io.github.minhhoang2608.devcaption.domain.InMemorySpeakerDirectory
import io.github.minhhoang2608.devcaption.domain.KeyCheckHistory
import io.github.minhhoang2608.devcaption.domain.KeyChecker
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStore
import io.github.minhhoang2608.devcaption.domain.LanguageDetector
import io.github.minhhoang2608.devcaption.domain.LiveServiceLauncher
import io.github.minhhoang2608.devcaption.domain.LiveSessionController
import io.github.minhhoang2608.devcaption.domain.LiveTranslator
import io.github.minhhoang2608.devcaption.domain.MicPermission
import io.github.minhhoang2608.devcaption.domain.ModelAvailability
import io.github.minhhoang2608.devcaption.domain.ModelCatalog
import io.github.minhhoang2608.devcaption.domain.ModelHealth
import io.github.minhhoang2608.devcaption.domain.ModelListManager
import io.github.minhhoang2608.devcaption.domain.NoDraftTranslator
import io.github.minhhoang2608.devcaption.domain.NotificationPermission
import io.github.minhhoang2608.devcaption.domain.NotificationPromptStore
import io.github.minhhoang2608.devcaption.domain.ObservableKeyStore
import io.github.minhhoang2608.devcaption.domain.OfflinePackManager
import io.github.minhhoang2608.devcaption.domain.OpenRouterSessionSummarizer
import io.github.minhhoang2608.devcaption.domain.ProtectedModelTranslateEngine
import io.github.minhhoang2608.devcaption.domain.ProtectedTranslateEngine
import io.github.minhhoang2608.devcaption.domain.RateLimiter
import io.github.minhhoang2608.devcaption.domain.ReadinessChecker
import io.github.minhhoang2608.devcaption.domain.RealLiveTranslator
import io.github.minhhoang2608.devcaption.domain.RealModelHealth
import io.github.minhhoang2608.devcaption.domain.RealModelListManager
import io.github.minhhoang2608.devcaption.domain.RealReadinessChecker
import io.github.minhhoang2608.devcaption.domain.RecentLatencyLog
import io.github.minhhoang2608.devcaption.domain.SentenceStartTranslateEngine
import io.github.minhhoang2608.devcaption.domain.SessionDeletion
import io.github.minhhoang2608.devcaption.domain.SessionRecorder
import io.github.minhhoang2608.devcaption.domain.SessionRecordingObserver
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.domain.SessionSummarizer
import io.github.minhhoang2608.devcaption.domain.SessionSummaryCoordinator
import io.github.minhhoang2608.devcaption.domain.SettingsRepository
import io.github.minhhoang2608.devcaption.domain.SlidingWindowRateLimiter
import io.github.minhhoang2608.devcaption.domain.SpeakerDirectory
import io.github.minhhoang2608.devcaption.domain.SpeakerLabels
import io.github.minhhoang2608.devcaption.domain.SpeechEngine
import io.github.minhhoang2608.devcaption.domain.SpeechKeyterms
import io.github.minhhoang2608.devcaption.domain.SummaryRetry
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.domain.TextPromptInputs
import io.github.minhhoang2608.devcaption.domain.TranslateEngine
import io.github.minhhoang2608.devcaption.domain.UsageCounter
import io.github.minhhoang2608.devcaption.domain.defaultSessionStamp
import io.github.minhhoang2608.devcaption.domain.image.ImageRef
import io.github.minhhoang2608.devcaption.domain.image.ImageSource
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslator
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslatorImpl
import io.github.minhhoang2608.devcaption.domain.image.LayoutAnalyzer
import io.github.minhhoang2608.devcaption.domain.image.TextRecognizer
import io.github.minhhoang2608.devcaption.service.AndroidLiveServiceLauncher
import io.github.minhhoang2608.devcaption.ui.glossary.ContentResolverGlossaryFileIo
import io.github.minhhoang2608.devcaption.ui.glossary.GlossaryFileIo
import io.github.minhhoang2608.devcaption.ui.history.HistoryViewModel
import io.github.minhhoang2608.devcaption.ui.image.AndroidOverlayLoader
import io.github.minhhoang2608.devcaption.ui.image.OverlayLoader
import io.github.minhhoang2608.devcaption.ui.translate.AndroidClipboard
import io.github.minhhoang2608.devcaption.ui.translate.Clipboard
import io.github.minhhoang2608.devcaption.ui.translate.IncomingTextBus
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit
import kotlin.coroutines.ContinuationInterceptor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient

/** Manual DI container. The only place that reads the E2E flag. */
class AppContainer(
  private val appContext: Context,
  val isE2E: Boolean,
  private val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
  /** Test seams: let tests prove the E2E container never builds an HTTP client. */
  private val httpClientFactory: () -> OkHttpClient = ::defaultHttpClient,
  private val openRouterClientFactory: () -> OkHttpClient = ::openRouterClient,
) {
  val engines: Engines by lazy { if (isE2E) FakeEngines else RealEngines }

  /**
   * Text translation used by the screens: the [textTranslationChain], with a sentence that starts
   * with a kept term capitalised (#321), that also saves every successful result to history.
   */
  val translateEngine: TranslateEngine by lazy {
    HistoryRecordingTranslateEngine(
      SentenceStartTranslateEngine(textTranslationChain, glossaryRepository::all),
      historyRepository,
      clock,
    )
  }

  /**
   * Always wrapped by the mask/restore layer. The OpenRouter engine reads "Giữ thuật ngữ" and the
   * glossary per call through [TextPromptInputs]. Live captions use this one, so they are not saved
   * to history.
   */
  val textTranslationChain: TranslateEngine by lazy {
    if (isE2E)
      ProtectedTranslateEngine(
        FakeTranslateEngine(
          e2eHooks = true,
          textEngine = { settingsRepository.settings.first().textEngine },
        )
      )
    else {
      val inputs = TextPromptInputs(settingsRepository, glossaryRepository)
      FallbackTranslateEngine(
        ProtectedModelTranslateEngine(
          OpenRouterTranslateEngine(
            openRouterClientFactory(),
            keyStore,
            settingsRepository,
            keepTerms = inputs::keepTerms,
            glossaryLines = inputs::glossaryLines,
          )
        ),
        offlineTranslateEngine,
        settingsRepository,
        keyStore,
        rateLimiter,
        usageCounter,
        clock,
        modelAvailability,
      )
    }
  }
  val usageCounter: UsageCounter by lazy {
    if (isE2E) seededUsageCounter()
    else RoomUsageCounter(database.usageDayDao(), settingsRepository)
  }

  private fun seededUsageCounter() =
    FakeUsageCounter().apply {
      val now = Instant.now()
      runBlocking {
        repeat(3) { record(now) }
        repeat(2) { recordOffline(now) }
        recordDeepgramSeconds(now, 90)
        val earlier = now.minus(2, ChronoUnit.DAYS)
        repeat(5) { record(earlier) }
        recordOffline(earlier)
        recordDeepgramSeconds(earlier, 600)
      }
    }

  /** One shared limiter (18 calls / 60 s); not consumed until the engine chain ticket. */
  val rateLimiter: RateLimiter by lazy {
    if (isE2E) FakeRateLimiter() else SlidingWindowRateLimiter()
  }
  val languageDetector = LanguageDetector
  val incomingTextBus = IncomingTextBus()
  val clipboard: Clipboard by lazy { AndroidClipboard(appContext) }
  val clock: Clock = Clock.systemUTC()

  /**
   * How long the "Đã xoá" undo bar stays. Users always get the documented 5 s; the E2E build keeps
   * it for [E2E_HISTORY_UNDO_MILLIS] so a slow emulator cannot race the Maestro tap (#623).
   */
  val historyUndoMillis: Long = if (isE2E) E2E_HISTORY_UNDO_MILLIS else HistoryViewModel.UNDO_MILLIS

  /** The newest live translation timings, for "Sao chép log thời gian dịch"; also logcat. */
  val latencyLog: RecentLatencyLog by lazy {
    RecentLatencyLog(next = AndroidLatencyLog, clock = clock)
  }

  /** Room in normal builds; the Fake in E2E. */
  val glossaryRepository: GlossaryRepository by lazy {
    if (isE2E) FakeGlossaryRepository() else RoomGlossaryRepository(database)
  }

  val glossaryFileIo: GlossaryFileIo by lazy {
    if (isE2E) FakeGlossaryFileIo() else ContentResolverGlossaryFileIo(appContext)
  }

  val glossarySeeder: GlossarySeeder by lazy {
    GlossarySeeder(
      glossaryRepository,
      DataStoreSeedFlag(appContext.settingsDataStore),
      loadSeed = {
        appContext.assets.open("glossary-seed.json").use { it.readBytes().toString(Charsets.UTF_8) }
      },
    )
  }

  /** Deletes sessions that were hidden but never committed (the app ended during the undo time). */
  fun commitPendingSessionDeletes() {
    appScope.launch { sessionDeletion.commitPending() }
  }

  /** Seeds the built-in terms in the background on first run. E2E keeps its fixed Fake entries. */
  fun seedGlossary() {
    if (isE2E) return
    appScope.launch { glossarySeeder.seedIfNeeded() }
  }

  /** Room (with FTS4 search) in normal builds; the Fake in E2E. */
  val historyRepository: HistoryRepository by lazy {
    if (isE2E) FakeHistoryRepository() else RoomHistoryRepository(database.historyDao())
  }

  val sessionRepository: SessionRepository by lazy {
    // Check before the database is opened: opening creates the file.
    val seedE2e = isE2E && !appContext.getDatabasePath(AppDatabase.E2E_FILE_NAME).exists()
    RoomSessionRepository(database.sessionDao()).also { repo ->
      if (seedE2e) runBlocking { repo.seed(FakeSessionRepository.FIXTURE) }
    }
  }

  /** Records each live session (and its captions) into [sessionRepository]. */
  val sessionRecordingObserver: SessionRecordingObserver by lazy {
    SessionRecordingObserver(
      liveSessionController.state,
      liveSessionController::sessionCaptions,
      liveSessionController.sessionNumber,
      liveSessionController.continuedSessionId,
      sessionRepository,
      recorderFactory = {
        SessionRecorder(sessionRepository, clock, speakers = speakerDirectory.speakers) { startedAt
          ->
          appContext.getString(
            R.string.session_default_title,
            defaultSessionStamp(startedAt, ZoneId.systemDefault()),
          )
        }
      },
      // One thread: SessionRecorder is not thread-safe.
      scope = singleThreadScope(),
      onSessionSaved = sessionSummaryCoordinator::onSessionStopped,
    )
  }

  /** Hides a session with undo and deletes it for good after [historyUndoMillis]. */
  val sessionDeletion: SessionDeletion by lazy {
    SessionDeletion(
      sessionRepository,
      sessionRecordingObserver.recordingSessionId,
      historyUndoMillis,
      appScope,
    )
  }

  /** What the transcript's retry button calls. */
  val summaryRetry: SummaryRetry by lazy { SummaryRetry(sessionSummaryCoordinator::retry) }

  /** Summarises sessions in the app scope; the transcript UI calls its `retry`. */
  val sessionSummaryCoordinator: SessionSummaryCoordinator by lazy {
    SessionSummaryCoordinator(sessionRepository, sessionSummarizer, appScope)
  }

  val database: AppDatabase by lazy {
    if (isE2E) AppDatabase.build(appContext, AppDatabase.E2E_FILE_NAME)
    else AppDatabase.build(appContext)
  }

  /** Keystore-encrypted keys and DataStore settings in normal builds; Fakes in E2E. */
  private val observableKeyStore: ObservableKeyStore by lazy {
    ObservableKeyStore(
      if (isE2E) InMemoryKeyStore()
      else AndroidKeyStore(appContext.secureKeysDataStore, AndroidKeystoreCipher())
    )
  }

  val keyStore: KeyStore
    get() = observableKeyStore

  /** The service of every key saved in Cài đặt. */
  val keySaves: Flow<KeyService>
    get() = observableKeyStore.saves

  /** E2E only: saves dummy keys so a flow can skip Cài đặt. Does nothing in normal builds. */
  suspend fun prefillE2eKeys() {
    if (!isE2E) return
    keyStore.save(KeyService.OPENROUTER, "sk-e2e-dummy")
    keyStore.save(KeyService.DEEPGRAM, "sk-e2e-dummy")
  }

  /** E2E only: removes the seeded session, for the empty Phiên họp. Not for normal builds. */
  suspend fun clearE2eSessions() {
    if (!isE2E) return
    sessionRepository.sessions("").first().forEach { sessionRepository.deleteSession(it.id) }
  }

  val settingsRepository: SettingsRepository by lazy {
    val stored = DataStoreSettingsRepository(appContext.settingsDataStore)
    // The colour mode is on disk in E2E too, so a flow can restart the app and still see it.
    if (isE2E)
      FakeSettingsRepository(AppSettings(themeMode = stored.themeModeNow()), stored::setThemeMode)
    else stored
  }

  /** Network clients; Fakes in E2E mode. */
  /** Built only outside E2E mode, so the E2E build never creates a network client. */
  private val httpClient: OkHttpClient by lazy { httpClientFactory() }
  val keyChecker: KeyChecker by lazy {
    if (isE2E) FakeKeyChecker()
    else
      RealKeyChecker(
        keyStore,
        mapOf(
          KeyService.OPENROUTER to OpenRouterKeyChecker(httpClient),
          KeyService.DEEPGRAM to DeepgramKeyChecker(httpClient),
          KeyService.SONIOX to SonioxKeyChecker(httpClient),
        ),
      )
  }

  /** Last check answer per key: DataStore in normal builds, in memory in E2E. */
  val keyCheckHistory: KeyCheckHistory by lazy {
    if (isE2E) FakeKeyCheckHistory() else DataStoreKeyCheckHistory(appContext.settingsDataStore)
  }

  /** The installed version; a fixed one in E2E. */
  val appVersionInfo: AppVersionInfo by lazy {
    if (isE2E) FakeAppVersionInfo() else AndroidAppVersionInfo(appContext)
  }
  val modelCatalog: ModelCatalog by lazy {
    if (isE2E) FakeModelCatalog() else OpenRouterModelCatalog(httpClient)
  }

  /** Unavailable model ids: DataStore in normal builds, in memory in E2E. */
  val modelAvailability: ModelAvailability by lazy {
    if (isE2E) FakeModelAvailability() else DataStoreModelAvailability(appContext.settingsDataStore)
  }

  /** Validates typed model ids and refreshes availability; no network in E2E. */
  val modelListManager: ModelListManager by lazy {
    if (isE2E) FakeModelListManager(settingsRepository, modelAvailability)
    else RealModelListManager(settingsRepository, modelCatalog, modelAvailability)
  }
  val offlinePackManager: OfflinePackManager by lazy {
    if (isE2E) FakeOfflinePackManager()
    else MlKitOfflinePackManager(MlKitTranslateModelStore(), AndroidWifiStatus(appContext))
  }

  /** Offline ML Kit engine with glossary and protected segments; not yet wired into a chain. */
  val offlineTranslateEngine: TranslateEngine by lazy {
    ProtectedTranslateEngine(
      MlKitTranslateEngine(
        if (isE2E) FakeOfflineTranslator() else MlKitOfflineTranslator(),
        offlinePackManager,
        // The user's terms first, so their translation of a name wins over keeping it English.
        { glossaryRepository.all() + SpeechKeyterms.KEEP_ENGLISH_ENTRIES },
      )
    )
  }

  /** E2E only: which scripted speech behaviour the fakes play. Set from a launch argument. */
  @Volatile var e2eSpeechScenario: E2eSpeechScenario = E2eSpeechScenario.DEFAULT

  /** E2E only: which scripted image behaviour the fakes play. Set from a launch argument. */
  @Volatile var e2eImageScenario: E2eImageScenario = E2eImageScenario.NORMAL

  /** E2E only: how the fake session summary behaves; read at each call. */
  @Volatile var e2eSummaryScenario: E2eSummaryScenario = E2eSummaryScenario.NORMAL

  /** The Fake of the current scenario in E2E, the real implementation otherwise. */
  val imageSource: ImageSource by lazy {
    if (isE2E) FakeImageSource(e2eImageScenario) else AndroidImageSource(appContext.contentResolver)
  }

  /** The Fake of the current scenario in E2E, the real implementation otherwise. */
  val textRecognizer: TextRecognizer by lazy {
    if (isE2E) FakeTextRecognizer(e2eImageScenario)
    else LazyTextRecognizer { MlKitTextRecognizer() }
  }

  /** The Fake in E2E, the real pipeline through the text engine chain otherwise. */
  val imageTranslator: ImageTranslator by lazy {
    if (isE2E)
      FakeImageTranslator(
        imageSource,
        textRecognizer,
        layout =
          when (e2eImageScenario) {
            E2eImageScenario.CHAT -> LayoutScenario.CHAT
            E2eImageScenario.BLOG -> LayoutScenario.BLOG
            else -> null
          },
        canSendImage = {
          val s = settingsRepository.settings.first()
          ImageUploadPolicy.canSend(s, s.offlineOnly, s.textEngine == TextEngine.MLKIT)
        },
      )
    else
      ImageTranslatorImpl(
        imageSource,
        textRecognizer,
        textTranslationChain,
        historyRepository,
        clock,
        settingsRepository,
        layoutAnalyzer,
        latencyLog,
      )
  }

  /** The vision layout step; shares the rate limiter and the daily counter with the text chain. */
  private val layoutAnalyzer: LayoutAnalyzer by lazy {
    OpenRouterLayoutAnalyzer(
      openRouterClientFactory(),
      keyStore,
      settingsRepository,
      rateLimiter,
      usageCounter,
      modelCatalog,
      clock,
    )
  }

  /** The Fake in E2E, the real bitmap and text measuring otherwise. */
  val overlayLoader: OverlayLoader by lazy {
    if (isE2E) FakeOverlayLoader()
    else
      AndroidOverlayLoader(
        imageSource,
        AndroidOverlayLoader.scaledDensity(appContext.resources.displayMetrics),
      )
  }

  /** Camera temp files; the cache/images folder shared through the FileProvider. */
  val tempImageStore: TempImageStore by lazy { TempImageStore(appContext) }

  /** The Uri the image buttons open in E2E, because Maestro cannot drive the system picker. */
  val e2eImageFixtureUri: String? = if (isE2E) "e2e://image/fixture" else null

  /** Deletes a camera temp file by its Uri; ignores anything else. Safe off the main thread. */
  fun deleteTempImage(uri: String) {
    if (!isE2E) tempImageStore.deleteByUri(uri)
  }

  /** Outlives any ViewModel: the offline pack download must not stop when Cài đặt closes. */
  val offlinePackScope: CoroutineScope
    get() = appScope

  /** Runs temp-file deletes off the main thread, outliving any ViewModel. */
  val imageCleanupScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  val imageTempCleanup: suspend (ImageRef) -> Unit = { deleteTempImage(it.uri) }

  private val e2eDeepgramFactory: () -> SpeechEngine by lazy { e2eSpeechScenario.deepgramFactory() }
  private val e2eSonioxFactory: () -> SpeechEngine by lazy { e2eSpeechScenario.sonioxFactory() }

  /** Deepgram outside E2E mode; the scripted Fake of the current scenario in E2E. */
  val speechEngineFactory: () -> SpeechEngine = {
    if (isE2E) e2eDeepgramFactory()
    else
      DeepgramSocket(
        httpClient,
        keyStore,
        keyterms = { SpeechKeyterms.select(glossaryRepository.all()) },
      )
  }

  /** Soniox, the backup speech engine; the scripted Fake of the current scenario in E2E. */
  val sonioxEngineFactory: () -> SpeechEngine = {
    if (isE2E) e2eSonioxFactory()
    else
      SonioxSpeechEngine(
        httpClient,
        keyStore,
        terms = { SpeechKeyterms.select(glossaryRepository.all()) },
      )
  }

  val audioSource: AudioSource by lazy {
    if (isE2E) FakeAudioSource() else @Suppress("MissingPermission") AudioRecordSource()
  }

  /** The system's answer in the E2E build too, so that a flow can deny the permission. */
  val micPermission: MicPermission by lazy { AndroidMicPermission(appContext) }

  val notificationPermission: NotificationPermission by lazy {
    AndroidNotificationPermission(appContext)
  }

  val notificationPromptStore: NotificationPromptStore by lazy {
    DataStoreNotificationPromptStore(appContext.settingsDataStore)
  }

  /** The rows shown on Trực tiếp before listening; local data only, no network client. */
  val readinessChecker: ReadinessChecker by lazy {
    if (isE2E) FakeReadinessChecker()
    else RealReadinessChecker(micPermission, keyStore, settingsRepository, usageCounter, clock)
  }

  /** One LLM call per caption batch with ML Kit as the fallback; the Fake in E2E. */
  val liveTranslator: LiveTranslator by lazy {
    if (isE2E)
      FakeLiveTranslator(
        mapOf(
          "Can we move the release to Thursday?" to
            "Chúng ta có thể dời ngày release sang thứ Năm không?"
        )
      )
    else
      RealLiveTranslator(
        OpenRouterTranslateEngine(openRouterClientFactory(), keyStore, settingsRepository),
        offlineTranslateEngine,
        settingsRepository,
        keyStore,
        glossaryRepository,
        usageCounter,
        modelAvailability,
        clock,
        rateLimiter = rateLimiter,
        latencyLog = latencyLog,
        modelHealth = modelHealth,
      )
  }

  /** Per-model 4xx streaks for the live captions; in memory only. */
  val modelHealth: ModelHealth by lazy { if (isE2E) FakeModelHealth() else RealModelHealth(clock) }

  private fun singleThreadScope() =
    CoroutineScope(
      appScope.coroutineContext +
        (appScope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher)
          .limitedParallelism(1)
    )

  val liveServiceLauncher: LiveServiceLauncher by lazy { AndroidLiveServiceLauncher(appContext) }

  /** Real controller in both modes; E2E feeds it fake speech and a fake translator, no network. */
  val liveSessionController: LiveSessionController by lazy {
    RealLiveSessionController(
      audioSource,
      speechEngineFactory,
      liveTranslator,
      rateLimiter,
      liveServiceLauncher,
      // One thread: LiveContext and CaptionQueue are not thread-safe.
      singleThreadScope(),
      usageCounter,
      clock,
      settingsRepository,
      sonioxFactory = sonioxEngineFactory,
      hasKey = keyStore::hasKey,
      speakers = speakerDirectory,
      latencyLog = latencyLog,
      drafts = if (isE2E) NoDraftTranslator else EngineDraftTranslator(offlineTranslateEngine),
      sessions = sessionRepository,
      unavailable = modelAvailability.unavailable,
    )
  }

  /**
   * Session summary through OpenRouter; the Fake in E2E. It has its own client with a 60 s call
   * limit, because the 6 s of a caption is too short for a summary.
   */
  val sessionSummarizer: SessionSummarizer by lazy {
    if (isE2E) FakeSessionSummarizer { e2eSummaryScenario }
    else
      OpenRouterSessionSummarizer(
        engine =
          OpenRouterTranslateEngine(
            openRouterClientFactory().newBuilder().callTimeout(60, TimeUnit.SECONDS).build(),
            keyStore,
            settingsRepository,
          ),
        keyStore = keyStore,
        settings = settingsRepository,
        availability = modelAvailability,
        glossary = glossaryRepository,
        sessions = sessionRepository,
        labels = SpeakerLabels(appContext.getString(R.string.live_speaker_label)),
        me = appContext.getString(R.string.live_speaker_me),
        rateLimiter = rateLimiter,
        usageCounter = usageCounter,
        clock = clock,
      )
  }

  /** Names and the "Tôi" flag of the current live session; reset by each new session. */
  val speakerDirectory: SpeakerDirectory by lazy {
    val labels = SpeakerLabels(appContext.getString(R.string.live_speaker_label))
    if (isE2E) FakeSpeakerDirectory(labels) else InMemorySpeakerDirectory(labels)
  }
}

private fun defaultHttpClient(): OkHttpClient =
  OkHttpClient.Builder()
    .connectTimeout(10, TimeUnit.SECONDS)
    .readTimeout(10, TimeUnit.SECONDS)
    .build()

/** Undo window of the history delete in the E2E build only (#623). */
const val E2E_HISTORY_UNDO_MILLIS = 30_000L
