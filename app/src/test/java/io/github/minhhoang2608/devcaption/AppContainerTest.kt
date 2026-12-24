package io.github.minhhoang2608.devcaption

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.data.RealEngines
import io.github.minhhoang2608.devcaption.data.db.RoomHistoryRepository
import io.github.minhhoang2608.devcaption.data.db.RoomSessionRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeEngines
import io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeLiveTranslator
import io.github.minhhoang2608.devcaption.data.fake.FakeSpeechEngine
import io.github.minhhoang2608.devcaption.data.fake.FakeTranslateEngine
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.data.live.RealLiveSessionController
import io.github.minhhoang2608.devcaption.data.usage.RoomUsageCounter
import io.github.minhhoang2608.devcaption.domain.GlossaryRepository
import io.github.minhhoang2608.devcaption.domain.HistoryRecordingTranslateEngine
import io.github.minhhoang2608.devcaption.domain.ProtectedTranslateEngine
import io.github.minhhoang2608.devcaption.domain.RealLiveTranslator
import io.github.minhhoang2608.devcaption.domain.SentenceStartTranslateEngine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@OptIn(ExperimentalCoroutinesApi::class)
class AppContainerTest {
  private val context: Context = ApplicationProvider.getApplicationContext()

  @Test
  fun e2eUsesFakeEnginesAndOnDiskE2eDatabase() {
    val container = AppContainer(context, isE2E = true)
    assertSame(FakeEngines, container.engines)
    assertEquals("devcaption-e2e.db", container.database.openHelper.databaseName)
    container.database.close()
  }

  @Test
  fun e2eBuildsTheSummaryCoordinatorWithoutAnHttpClient() {
    val container =
      AppContainer(
        context,
        isE2E = true,
        httpClientFactory = { error("no HTTP client in E2E") },
        openRouterClientFactory = { error("no HTTP client in E2E") },
      )
    assertTrue(container.sessionSummaryCoordinator.toString().isNotEmpty())
    container.database.close()
  }

  @Test
  fun historyUndoWindowIsLongOnlyInE2e() {
    val e2e = AppContainer(context, isE2E = true)
    val normal = AppContainer(context, isE2E = false)
    assertEquals(30_000L, e2e.historyUndoMillis)
    assertEquals(5_000L, normal.historyUndoMillis)
    e2e.database.close()
    normal.database.close()
  }

  @Test
  fun normalBuildUsesRealEnginesAndFileDatabase() {
    val container = AppContainer(context, isE2E = false)
    assertSame(RealEngines, container.engines)
    org.junit.Assert.assertEquals("devcaption.db", container.database.openHelper.databaseName)
    container.database.close()
  }

  @Test
  fun keyCheckerAndCatalogAreRealOutsideE2eAndFakeInE2e() {
    val real = AppContainer(context, isE2E = false)
    assertTrue(real.keyChecker is io.github.minhhoang2608.devcaption.data.RealKeyChecker)
    assertTrue(
      real.modelCatalog is io.github.minhhoang2608.devcaption.data.openrouter.OpenRouterModelCatalog
    )
    val services = io.github.minhhoang2608.devcaption.domain.KeyService.entries
    val checkerMap =
      io.github.minhhoang2608.devcaption.data.RealKeyChecker::class
        .java
        .declaredFields
        .firstOrNull { Map::class.java.isAssignableFrom(it.type) }
        ?.also { it.isAccessible = true }
        ?.get(real.keyChecker) as? Map<*, *>
    assertTrue(checkerMap != null && checkerMap.keys.containsAll(services))
    val e2e = AppContainer(context, isE2E = true)
    assertTrue(e2e.keyChecker is io.github.minhhoang2608.devcaption.data.fake.FakeKeyChecker)
    assertTrue(e2e.modelCatalog is io.github.minhhoang2608.devcaption.data.fake.FakeModelCatalog)
  }

  @Test
  fun e2eExposesTranslationFakes() {
    val c = AppContainer(context, isE2E = true)
    val e2eEngine = c.textTranslationChain as ProtectedTranslateEngine
    assertTrue(e2eEngine.inner is FakeTranslateEngine)
    assertTrue(
      AppContainer(context, isE2E = false).textTranslationChain
        is io.github.minhhoang2608.devcaption.domain.FallbackTranslateEngine
    )
    assertTrue(c.usageCounter is FakeUsageCounter)
    assertTrue(AppContainer(context, isE2E = false).usageCounter is RoomUsageCounter)
  }

  @Test
  fun e2eUsageCounterIsSeeded() {
    val days =
      kotlinx.coroutines.runBlocking {
        AppContainer(context, isE2E = true).usageCounter.lastDays(java.time.Instant.now(), 7)
      }
    assertTrue(days.any { it.llmCalls > 0 })
  }

  @Test
  fun glossaryRepositoryIsStableInBothModes() {
    for (e2e in listOf(true, false)) {
      val c = AppContainer(context, isE2E = e2e)
      val repo: GlossaryRepository = c.glossaryRepository
      assertTrue(repo.javaClass.simpleName.isNotEmpty())
      assertSame(c.glossaryRepository, c.glossaryRepository)
    }
  }

  @Test
  fun historyRepositoryIsStableInBothModes() {
    for (e2e in listOf(true, false)) {
      val c = AppContainer(context, isE2E = e2e)
      assertEquals(e2e, c.historyRepository is FakeHistoryRepository)
      if (!e2e) assertTrue(c.historyRepository is RoomHistoryRepository)
      assertSame(c.historyRepository, c.historyRepository)
    }
  }

  @Test
  fun sessionRepositoryIsStableInBothModes() {
    for (e2e in listOf(true, false)) {
      val c = AppContainer(context, isE2E = e2e)
      assertTrue(c.sessionRepository is RoomSessionRepository)
      assertSame(c.sessionRepository, c.sessionRepository)
    }
  }

  @Test
  fun e2eSessionDatabaseIsSeededOnceAndSurvivesANewContainer() =
    kotlinx.coroutines.test.runTest {
      context.deleteDatabase(io.github.minhhoang2608.devcaption.data.db.AppDatabase.E2E_FILE_NAME)
      val first = AppContainer(context, isE2E = true)
      val seeded = first.sessionRepository.sessions("").first()
      assertEquals(listOf("Sprint planning"), seeded.map { it.title })
      first.sessionRepository.renameSession(1, "Demo E2E")
      first.database.close()

      val second = AppContainer(context, isE2E = true)
      val again = second.sessionRepository.sessions("").first()
      assertEquals(listOf("Demo E2E"), again.map { it.title })
      second.database.close()
      context.deleteDatabase(io.github.minhhoang2608.devcaption.data.db.AppDatabase.E2E_FILE_NAME)
    }

  @Test
  fun releaseSessionDatabaseIsNotSeeded() =
    kotlinx.coroutines.test.runTest {
      val c = AppContainer(context, isE2E = false)
      assertTrue(c.sessionRepository.sessions("").first().isEmpty())
      c.database.close()
    }

  @Test
  fun settingsSingletonsAreStable() {
    for (e2e in listOf(true, false)) {
      val c = AppContainer(context, isE2E = e2e)
      assertSame(c.keyStore, c.keyStore)
      assertSame(c.settingsRepository, c.settingsRepository)
      assertSame(c.keyChecker, c.keyChecker)
      assertSame(c.modelCatalog, c.modelCatalog)
      assertSame(c.modelAvailability, c.modelAvailability)
      assertSame(c.modelListManager, c.modelListManager)
      assertSame(c.offlinePackManager, c.offlinePackManager)
    }
  }

  @Test
  fun e2eHooksOnlyInE2eContainer() =
    kotlinx.coroutines.test.runTest {
      val offline = FakeTranslateEngine.OFFLINE_INPUT
      val e2e = AppContainer(context, isE2E = true).translateEngine
      val real = AppContainer(context, isE2E = false).translateEngine
      val d = io.github.minhhoang2608.devcaption.domain.Direction.EN_VI
      org.junit.Assert.assertEquals(
        io.github.minhhoang2608.devcaption.domain.TranslationSource.MLKIT,
        e2e.translate(offline, d).source,
      )
      // The real engine has no hooks: without a stored key it goes offline, and the ML Kit pack
      // is not downloaded, so it fails before any network call.
      org.junit.Assert.assertThrows(
        io.github.minhhoang2608.devcaption.domain.TranslateError.OfflinePackMissing::class.java
      ) {
        kotlinx.coroutines.runBlocking { real.translate(offline, d) }
      }
    }

  @Test
  fun e2eKeyStoreStartsEmpty() =
    kotlinx.coroutines.test.runTest {
      val store = AppContainer(context, isE2E = true).keyStore
      assertTrue(!store.hasKey(io.github.minhhoang2608.devcaption.domain.KeyService.OPENROUTER))
      assertTrue(!store.hasKey(io.github.minhhoang2608.devcaption.domain.KeyService.DEEPGRAM))
    }

  @Test
  fun e2ePrefillSavesDummyKeys() =
    kotlinx.coroutines.test.runTest {
      val c = AppContainer(context, isE2E = true)
      c.prefillE2eKeys()
      assertTrue(c.keyStore.hasKey(io.github.minhhoang2608.devcaption.domain.KeyService.OPENROUTER))
      assertTrue(c.keyStore.hasKey(io.github.minhhoang2608.devcaption.domain.KeyService.DEEPGRAM))
    }

  @Test
  fun prefillIsNoOpOutsideE2e() =
    kotlinx.coroutines.test.runTest {
      val c = AppContainer(context, isE2E = false)
      c.prefillE2eKeys()
      assertTrue(
        !c.keyStore.hasKey(io.github.minhhoang2608.devcaption.domain.KeyService.OPENROUTER)
      )
    }

  @Test
  fun rateLimiterPerModeAndStable() {
    val e = AppContainer(context, isE2E = true)
    assertTrue(e.rateLimiter is io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter)
    val n = AppContainer(context, isE2E = false)
    assertTrue(n.rateLimiter is io.github.minhhoang2608.devcaption.domain.SlidingWindowRateLimiter)
    assertSame(n.rateLimiter, n.rateLimiter)
  }

  @Test
  fun keyStoreAndSettingsUseRealClassesOnlyOutsideE2e() {
    val real = AppContainer(context, isE2E = false)
    assertTrue(
      real.keyStoreDelegate() is io.github.minhhoang2608.devcaption.data.secure.AndroidKeyStore
    )
    assertTrue(
      real.settingsRepository
        is io.github.minhhoang2608.devcaption.data.settings.DataStoreSettingsRepository
    )
    val e2e = AppContainer(context, isE2E = true)
    assertTrue(
      e2e.keyStoreDelegate() is io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
    )
    assertTrue(
      e2e.settingsRepository is io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
    )
  }

  @Test
  fun liveFakesRegisteredInBothModes() {
    for (e2e in listOf(true, false)) {
      val c = AppContainer(context, isE2E = e2e, appScope = TestScope())
      if (e2e) assertTrue(c.speechEngineFactory() is FakeSpeechEngine)
      else
        assertTrue(
          c.speechEngineFactory() is io.github.minhhoang2608.devcaption.data.deepgram.DeepgramSocket
        )
      assertTrue(
        c.liveSessionController
          is io.github.minhhoang2608.devcaption.data.live.RealLiveSessionController
      )
      assertSame(c.liveSessionController, c.liveSessionController)
    }
  }

  @Test
  fun e2eSpeechFactoriesAreFakesAndNormalOnesAreReal() {
    val e2e = AppContainer(context, isE2E = true, appScope = TestScope())
    assertTrue(e2e.speechEngineFactory() is FakeSpeechEngine)
    assertTrue(e2e.sonioxEngineFactory() is FakeSpeechEngine)
    val real = AppContainer(context, isE2E = false, appScope = TestScope())
    assertTrue(
      real.sonioxEngineFactory()
        is io.github.minhhoang2608.devcaption.data.soniox.SonioxSpeechEngine
    )
  }

  @Test
  fun e2eFailoverSwitchesToSonioxWithoutNetwork() =
    kotlinx.coroutines.test.runTest {
      var httpBuilt = 0
      val c =
        AppContainer(
          context,
          isE2E = true,
          appScope = backgroundScope,
          httpClientFactory = {
            httpBuilt++
            error("no network in E2E")
          },
          openRouterClientFactory = {
            httpBuilt++
            error("no network in E2E")
          },
        )
      c.e2eSpeechScenario =
        io.github.minhhoang2608.devcaption.data.fake.E2eSpeechScenario.DEEPGRAM_QUOTA
      c.keyStore.save(io.github.minhhoang2608.devcaption.domain.KeyService.OPENROUTER, "k")
      c.keyStore.save(io.github.minhhoang2608.devcaption.domain.KeyService.DEEPGRAM, "k")
      c.keyStore.save(io.github.minhhoang2608.devcaption.domain.KeyService.SONIOX, "k")
      val live = c.liveSessionController
      live.start()
      advanceTimeBy(15_000)
      runCurrent()
      assertEquals(
        io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine.SONIOX,
        live.activeEngine.value,
      )
      assertTrue(live.allCaptions.value.any { it.english.startsWith("Can we move") })
      assertTrue(live.allCaptions.value.any { it.english.startsWith("Sure, Thursday") })
      assertEquals(0, httpBuilt)
      live.stop()
    }

  @Test
  fun e2eFailoverWithoutSonioxKeyReportsNoCreditAndStops() =
    kotlinx.coroutines.test.runTest {
      val c = AppContainer(context, isE2E = true, appScope = backgroundScope)
      c.e2eSpeechScenario =
        io.github.minhhoang2608.devcaption.data.fake.E2eSpeechScenario.DEEPGRAM_QUOTA
      c.prefillE2eKeys()
      val live = c.liveSessionController
      live.start()
      advanceTimeBy(15_000)
      runCurrent()
      assertEquals(
        io.github.minhhoang2608.devcaption.domain.SpeechUnavailable(
          io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine.DEEPGRAM,
          io.github.minhhoang2608.devcaption.domain.SpeechUnavailableCause.OutOfCredit,
          sonioxKeyMissing = true,
        ),
        live.speechError.value,
      )
      assertEquals(io.github.minhhoang2608.devcaption.domain.ListenState.Idle, live.state.value)
    }

  @Test
  fun offlinePackManagerRealOutsideE2eAndFakeInE2e() {
    assertTrue(
      AppContainer(context, isE2E = false).offlinePackManager
        is io.github.minhhoang2608.devcaption.data.mlkit.MlKitOfflinePackManager
    )
    assertTrue(
      AppContainer(context, isE2E = true).offlinePackManager
        is io.github.minhhoang2608.devcaption.data.fake.FakeOfflinePackManager
    )
  }

  @Test
  fun e2eStartsOnDeepgramWithAutoSpeechSource() {
    val c = AppContainer(context, isE2E = true)
    org.junit.Assert.assertEquals(
      io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine.DEEPGRAM,
      c.liveSessionController.activeEngine.value,
    )
    val settings = kotlinx.coroutines.runBlocking { c.settingsRepository.settings.first() }
    org.junit.Assert.assertEquals(
      io.github.minhhoang2608.devcaption.domain.SpeechSource.AUTO,
      settings.speechSource,
    )
  }

  @Test
  fun e2eSeedGlossaryLeavesFakeRepositoryUntouched() {
    val container = AppContainer(context, isE2E = true)
    val before = kotlinx.coroutines.runBlocking { container.glossaryRepository.all() }
    container.seedGlossary()
    val after = kotlinx.coroutines.runBlocking { container.glossaryRepository.all() }
    assertEquals(before, after)
    container.database.close()
  }

  @Test
  fun offlineTranslateEngineWiring() {
    val real = AppContainer(context, isE2E = false)
    assertTrue(real.offlineTranslateEngine is ProtectedTranslateEngine)
    assertSame(real.offlineTranslateEngine, real.offlineTranslateEngine)
    val e2e = AppContainer(context, isE2E = true)
    assertTrue(e2e.offlineTranslateEngine is ProtectedTranslateEngine)
    e2e.database.close()
  }

  @Test
  fun modelAvailabilityAndListManagerRealOutsideE2eAndFakeInE2e() {
    val real = AppContainer(context, isE2E = false)
    assertTrue(
      real.modelAvailability
        is io.github.minhhoang2608.devcaption.data.settings.DataStoreModelAvailability
    )
    assertTrue(
      real.modelListManager is io.github.minhhoang2608.devcaption.domain.RealModelListManager
    )
    val e2e = AppContainer(context, isE2E = true)
    assertTrue(
      e2e.modelAvailability is io.github.minhhoang2608.devcaption.data.fake.FakeModelAvailability
    )
    assertTrue(
      e2e.modelListManager is io.github.minhhoang2608.devcaption.data.fake.FakeModelListManager
    )
  }

  @Test
  fun e2eLiveControllerTranslatesWithFakeEngineWithoutNetwork() {
    val scope = TestScope()
    val c =
      AppContainer(
        context,
        isE2E = true,
        appScope = scope,
        httpClientFactory = { error("network must not be used in E2E") },
      )
    kotlinx.coroutines.runBlocking { c.prefillE2eKeys() }
    val live = c.liveSessionController
    live.start()
    scope.advanceTimeBy(8_000)
    scope.runCurrent()
    val final = live.captions.value.first { !it.isInterim }
    assertEquals("Chúng ta có thể dời ngày release sang thứ Năm không?", final.vietnamese)
    live.stop()
  }

  @Test
  fun liveCaptionTranslatorIsNotTheRecordingEngine() {
    for (e2e in listOf(true, false)) {
      val c = AppContainer(context, isE2E = e2e)
      val recording = c.translateEngine as HistoryRecordingTranslateEngine
      val sentenceStart = recording.delegate as SentenceStartTranslateEngine
      assertSame(c.textTranslationChain, sentenceStart.delegate)
      val live = c.liveSessionController as RealLiveSessionController
      if (e2e) assertTrue(live.liveTranslator is FakeLiveTranslator)
      else assertTrue(live.liveTranslator is RealLiveTranslator)
    }
  }

  @Test
  fun historyRepositoryResolvesRoomInNormalAndFakeInE2e() {
    val normal = AppContainer(context, isE2E = false)
    assertTrue(normal.historyRepository is RoomHistoryRepository)
    assertTrue(normal.translateEngine is HistoryRecordingTranslateEngine)
    normal.database.close()
    val e2e = AppContainer(context, isE2E = true)
    assertTrue(e2e.historyRepository is FakeHistoryRepository)
    assertTrue(e2e.translateEngine is HistoryRecordingTranslateEngine)
  }

  @Test
  fun e2eTranslationIsSavedToFakeHistory() =
    kotlinx.coroutines.test.runTest {
      val c = AppContainer(context, isE2E = true)
      c.translateEngine.translate(
        "The deployment failed on staging.",
        io.github.minhhoang2608.devcaption.domain.Direction.EN_VI,
      )
      val items = c.historyRepository.observe("", false).first()
      assertEquals("The deployment failed on staging.", items.single().source)
    }

  @Test
  fun speakerDirectoryFakeInE2eAndInMemoryOtherwise() {
    val e2e = AppContainer(context, isE2E = true, appScope = TestScope())
    assertTrue(
      e2e.speakerDirectory is io.github.minhhoang2608.devcaption.data.fake.FakeSpeakerDirectory
    )
    assertSame(e2e.speakerDirectory, e2e.speakerDirectory)
    val real = AppContainer(context, isE2E = false, appScope = TestScope())
    assertTrue(
      real.speakerDirectory is io.github.minhhoang2608.devcaption.domain.InMemorySpeakerDirectory
    )
    assertEquals("Người 1", real.speakerDirectory.displayName(0))
  }

  @Test
  fun imageFakesAreRegisteredInE2eOnly() {
    val e2e = AppContainer(context, isE2E = true)
    e2e.e2eImageScenario = io.github.minhhoang2608.devcaption.data.fake.E2eImageScenario.EMPTY
    assertTrue(e2e.imageSource is io.github.minhhoang2608.devcaption.data.fake.FakeImageSource)
    assertTrue(
      e2e.textRecognizer is io.github.minhhoang2608.devcaption.data.fake.FakeTextRecognizer
    )
    assertTrue(
      e2e.imageTranslator is io.github.minhhoang2608.devcaption.data.fake.FakeImageTranslator
    )
    assertSame(e2e.imageTranslator, e2e.imageTranslator)
    val events =
      kotlinx.coroutines.runBlocking {
        e2e.imageTranslator
          .translate(io.github.minhhoang2608.devcaption.domain.image.ImageRef("x"))
          .toList()
      }
    assertEquals(
      io.github.minhhoang2608.devcaption.domain.image.ImageProgress.NoText,
      events.last(),
    )
    val real = AppContainer(context, isE2E = false)
    assertTrue(real.imageSource !is io.github.minhhoang2608.devcaption.data.fake.FakeImageSource)
    assertTrue(
      real.imageTranslator !is io.github.minhhoang2608.devcaption.data.fake.FakeImageTranslator
    )
    e2e.database.close()
  }
}

private fun AppContainer.keyStoreDelegate() =
  (keyStore as io.github.minhhoang2608.devcaption.domain.ObservableKeyStore).delegate
