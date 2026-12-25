package io.github.minhhoang2608.devcaption.ui.settings

import io.github.minhhoang2608.devcaption.data.RealKeyChecker
import io.github.minhhoang2608.devcaption.data.fake.FakeKeyCheckHistory
import io.github.minhhoang2608.devcaption.data.fake.FakeKeyChecker
import io.github.minhhoang2608.devcaption.data.fake.FakeModelAvailability
import io.github.minhhoang2608.devcaption.data.fake.FakeModelCatalog
import io.github.minhhoang2608.devcaption.data.fake.FakeModelListManager
import io.github.minhhoang2608.devcaption.data.fake.FakeOfflinePackManager
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.data.openrouter.OpenRouterKeyChecker
import io.github.minhhoang2608.devcaption.data.openrouter.OpenRouterModelCatalog
import io.github.minhhoang2608.devcaption.domain.ImageUploadPolicy
import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.KeyChecker
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStatus
import io.github.minhhoang2608.devcaption.domain.ModelCatalog
import io.github.minhhoang2608.devcaption.domain.ModelListKind
import io.github.minhhoang2608.devcaption.domain.PackState
import io.github.minhhoang2608.devcaption.domain.RealModelListManager
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import io.github.minhhoang2608.devcaption.domain.ThemeMode
import io.github.minhhoang2608.devcaption.domain.VisionAiConsent
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val store = InMemoryKeyStore()
  private val checker = FakeKeyChecker()
  private val history = FakeKeyCheckHistory()
  private val or = KeyService.OPENROUTER
  private val dg = KeyService.DEEPGRAM
  private val fullKey = "sk-or-v1-xxxxabcd"

  @BeforeEach fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterEach fun tearDown() = Dispatchers.resetMain()

  private val repo = FakeSettingsRepository()
  private val pack = FakeOfflinePackManager(stepMs = 100)
  private val models = listOf("a:free", "b:free", "c:free", "d:free")
  private val availability = FakeModelAvailability()

  private val visionIds = listOf("v1:free", "v2:free", "v3:free")

  private fun TestScope.vm(
    kc: KeyChecker = checker,
    known: Set<String>? = (models + visionIds).toSet() + "openai/gpt-4o-mini",
  ) =
    SettingsViewModel(
        store,
        kc,
        history,
        repo,
        FakeModelCatalog(models, visionModels = visionIds),
        FakeModelListManager(repo, availability, known),
        availability,
        pack,
        CoroutineScope(dispatcher),
        dispatcher,
      )
      .also {
        it.loadCatalog()
        advanceUntilIdle()
      }

  private fun SettingsViewModel.section(s: KeyService) = state.value.keys.getValue(s)

  @Test
  fun save_clearsInput_andShowsMaskedKey() =
    runTest(dispatcher) {
      val vm = vm()
      vm.onInputChange(or, "  $fullKey ")
      vm.onSave(or)
      advanceUntilIdle()
      assertEquals("", vm.section(or).input)
      assertEquals("sk-…abcd", vm.section(or).masked)
      assertEquals(fullKey, store.read(or))
    }

  @Test
  fun save_blankInput_isIgnored() =
    runTest(dispatcher) {
      val vm = vm()
      vm.onInputChange(or, "   ")
      vm.onSave(or)
      advanceUntilIdle()
      assertNull(vm.section(or).masked)
      assertFalse(store.hasKey(or))
    }

  @Test
  fun init_loadsExistingMaskedKeys() =
    runTest(dispatcher) {
      store.save(dg, "dg-key-1234567890")
      assertEquals("dg-…7890", vm().section(dg).masked)
    }

  @Test
  fun state_toString_neverContainsFullKey() =
    runTest(dispatcher) {
      val vm = vm()
      vm.onInputChange(or, fullKey)
      assertFalse(vm.state.value.toString().contains(fullKey))
      vm.onSave(or)
      advanceUntilIdle()
      assertFalse(vm.state.value.toString().contains(fullKey))
    }

  private suspend fun TestScope.checkWith(r: KeyCheckResult): CheckUi? {
    store.save(or, fullKey)
    checker.result = r
    val vm = vm()
    vm.onCheck(or)
    advanceUntilIdle()
    return vm.section(or).result
  }

  @Test
  fun check_valid() =
    runTest(dispatcher) { assertEquals(CheckUi.Valid, checkWith(KeyCheckResult.Valid)) }

  @Test
  fun check_invalid() =
    runTest(dispatcher) { assertEquals(CheckUi.Invalid, checkWith(KeyCheckResult.Invalid)) }

  @Test
  fun check_noNetwork() =
    runTest(dispatcher) { assertEquals(CheckUi.NoNetwork, checkWith(KeyCheckResult.NoNetwork)) }

  @Test
  fun check_other429() =
    runTest(dispatcher) {
      assertEquals(
        CheckUi.Other(429, "rate limited"),
        checkWith(KeyCheckResult.Other("rate limited", 429)),
      )
    }

  @Test
  fun check_withoutSavedKey_doesNothing() =
    runTest(dispatcher) {
      val vm = vm()
      vm.onCheck(or)
      advanceUntilIdle()
      assertTrue(checker.checked.isEmpty())
      assertNull(vm.section(or).result)
    }

  @Test
  fun check_setsCheckingWhileRunning() =
    runTest(dispatcher) {
      store.save(or, fullKey)
      val gate = CompletableDeferred<KeyCheckResult>()
      val vm =
        vm(
          object : KeyChecker {
            override suspend fun check(service: KeyService) = gate.await()

            override suspend fun check(service: KeyService, key: String) = gate.await()
          }
        )
      vm.onCheck(or)
      runCurrent()
      assertTrue(vm.section(or).checking)
      assertFalse(vm.section(dg).checking)
      gate.complete(KeyCheckResult.Valid)
      advanceUntilIdle()
      assertFalse(vm.section(or).checking)
      assertEquals(CheckUi.Valid, vm.section(or).result)
    }

  @Test
  fun saveAgain_resetsOldResult() =
    runTest(dispatcher) {
      checkWith(KeyCheckResult.Invalid)
      val vm = vm()
      vm.onCheck(or)
      advanceUntilIdle()
      vm.onInputChange(or, "sk-or-v1-newkey9999")
      vm.onSave(or)
      advanceUntilIdle()
      assertNull(vm.section(or).result)
      assertEquals("sk-…9999", vm.section(or).masked)
    }

  @Test
  fun addCatalogModel_appendsAndDropsFromCatalog() =
    runTest(dispatcher) {
      repo.setModels(listOf("a:free"))
      val vm = vm()
      assertEquals(listOf("b:free", "c:free", "d:free"), vm.state.value.prefs.catalogModels)
      vm.onModelSheet(true)
      vm.onAddCatalogModel("c:free")
      advanceUntilIdle()
      assertEquals(listOf("a:free", "c:free"), vm.state.value.prefs.selectedModels)
      assertEquals(listOf("b:free", "d:free"), vm.state.value.prefs.catalogModels)
    }

  @Test
  fun addTypedKnownModel_appendsAndClearsInput() =
    runTest(dispatcher) {
      repo.setModels(listOf("a:free"))
      val vm = vm()
      vm.onModelSheet(true)
      vm.onModelIdInput("  openai/gpt-4o-mini ")
      vm.onAddTypedModel()
      advanceUntilIdle()
      assertEquals(listOf("a:free", "openai/gpt-4o-mini"), vm.state.value.prefs.selectedModels)
      assertEquals("", vm.state.value.prefs.modelIdInput)
      assertNull(vm.state.value.prefs.modelAddError)
    }

  @Test
  fun addTypedUnknownModel_showsNotFound_thenTypingClearsError() =
    runTest(dispatcher) {
      repo.setModels(listOf("a:free"))
      val vm = vm()
      vm.onModelSheet(true)
      vm.onModelIdInput("foo/unknown")
      vm.onAddTypedModel()
      advanceUntilIdle()
      assertEquals(ModelAddError.NotFound, vm.state.value.prefs.modelAddError)
      assertEquals("foo/unknown", vm.state.value.prefs.modelIdInput)
      assertEquals(listOf("a:free"), vm.state.value.prefs.selectedModels)
      vm.onModelIdInput("foo/unknow")
      assertNull(vm.state.value.prefs.modelAddError)
    }

  @Test
  fun addTypedModel_listUnreachable_showsUnverified() =
    runTest(dispatcher) {
      repo.setModels(listOf("a:free"))
      val vm = vm(known = null)
      vm.onModelSheet(true)
      vm.onModelIdInput("openai/gpt-4o-mini")
      vm.onAddTypedModel()
      advanceUntilIdle()
      assertEquals(ModelAddError.Unverified, vm.state.value.prefs.modelAddError)
      assertEquals(listOf("a:free"), vm.state.value.prefs.selectedModels)
    }

  @Test
  fun moveModel_reordersAndEdgesAreNoOps() =
    runTest(dispatcher) {
      repo.setModels(listOf("a:free", "b:free", "c:free"))
      val vm = vm()
      vm.onMoveModel("a:free", true)
      vm.onMoveModel("c:free", false)
      advanceUntilIdle()
      assertEquals(listOf("a:free", "b:free", "c:free"), vm.state.value.prefs.selectedModels)
      vm.onMoveModel("c:free", true)
      advanceUntilIdle()
      assertEquals(listOf("a:free", "c:free", "b:free"), vm.state.value.prefs.selectedModels)
      vm.onMoveModel("c:free", true)
      advanceUntilIdle()
      assertEquals(listOf("c:free", "a:free", "b:free"), vm.state.value.prefs.selectedModels)
    }

  @Test
  fun removeModel_removes_butKeepsLastOne() =
    runTest(dispatcher) {
      repo.setModels(listOf("a:free", "b:free"))
      val vm = vm()
      vm.onRemoveModel("a:free")
      advanceUntilIdle()
      assertEquals(listOf("b:free"), vm.state.value.prefs.selectedModels)
      vm.onRemoveModel("b:free")
      advanceUntilIdle()
      assertEquals(listOf("b:free"), vm.state.value.prefs.selectedModels)
    }

  @Test
  fun openingSettings_marksModelsMissingFromOpenRouter() =
    runTest(dispatcher) {
      repo.setModels(listOf("a:free", "gone/model"))
      availability.markUnavailable("a:free")
      val vm = vm()
      assertEquals(setOf("gone/model"), vm.state.value.prefs.unavailable)
    }

  @Test
  fun captionSize_isClampedAndEnglishDerived() =
    runTest(dispatcher) {
      val vm = vm()
      assertEquals(20, vm.state.value.prefs.captionViSp)
      assertEquals(14, vm.state.value.prefs.captionEnSp)
      vm.onCaptionSize(40)
      advanceUntilIdle()
      assertEquals(32, vm.state.value.prefs.captionViSp)
      assertEquals(22, vm.state.value.prefs.captionEnSp)
      vm.onCaptionSize(5)
      advanceUntilIdle()
      assertEquals(16, vm.state.value.prefs.captionViSp)
      assertEquals(11, vm.state.value.prefs.captionEnSp)
    }

  @Test
  fun dailyCap_validSavesInvalidKeepsStoredValue() =
    runTest(dispatcher) {
      val vm = vm()
      assertEquals("1.000", vm.state.value.prefs.dailyCapInput)
      vm.onDailyCapInput("500")
      advanceUntilIdle()
      assertEquals(500, repo.settings.first().dailyCap)
      assertFalse(vm.state.value.prefs.dailyCapError)
      for (bad in listOf("", "0", "abc")) {
        vm.onDailyCapInput(bad)
        advanceUntilIdle()
        assertTrue(vm.state.value.prefs.dailyCapError, bad)
        assertEquals(500, repo.settings.first().dailyCap)
      }
    }

  @Test
  fun formatDailyCap_usesDotGrouping() {
    assertEquals("1.000", formatDailyCap(1000))
    assertEquals("999", formatDailyCap(999))
    assertEquals("1.234.567", formatDailyCap(1234567))
  }

  @Test
  fun themeMode_defaultsToAuto_andSelectionUpdatesRepository() =
    runTest(dispatcher) {
      val vm = vm()
      assertEquals(ThemeMode.AUTO, vm.state.value.prefs.themeMode)
      listOf(ThemeMode.DARK, ThemeMode.LIGHT, ThemeMode.AUTO).forEach {
        vm.onThemeMode(it)
        advanceUntilIdle()
        assertEquals(it, repo.settings.first().themeMode)
        assertEquals(it, vm.state.value.prefs.themeMode)
      }
    }

  @Test
  fun offlineOnly_followsRepo() =
    runTest(dispatcher) {
      val vm = vm()
      assertFalse(vm.state.value.prefs.offlineOnly)
      vm.onOfflineOnly(true)
      advanceUntilIdle()
      assertTrue(repo.settings.first().offlineOnly)
      assertTrue(vm.state.value.prefs.offlineOnly)
    }

  @Test
  fun perMinuteLimit_defaultsOnAndFollowsRepo() =
    runTest(dispatcher) {
      val vm = vm()
      assertTrue(vm.state.value.prefs.perMinuteLimit)
      vm.onPerMinuteLimit(false)
      advanceUntilIdle()
      assertFalse(repo.settings.first().perMinuteLimit)
      assertFalse(vm.state.value.prefs.perMinuteLimit)
    }

  @Test
  fun pack_downloadsThenDeletes() =
    runTest(dispatcher) {
      val vm = vm()
      assertEquals(PackState.NotDownloaded, vm.state.value.prefs.pack)
      vm.onDownloadPack()
      runCurrent()
      assertEquals(PackState.Downloading(0), vm.state.value.prefs.pack)
      advanceTimeBy(150)
      runCurrent()
      assertEquals(PackState.Downloading(25), vm.state.value.prefs.pack)
      advanceUntilIdle()
      assertEquals(PackState.Downloaded, vm.state.value.prefs.pack)
      vm.onDeletePack()
      advanceUntilIdle()
      assertEquals(PackState.NotDownloaded, vm.state.value.prefs.pack)
    }

  private fun TestScope.packVm() =
    SettingsViewModel(
      store,
      checker,
      history,
      repo,
      FakeModelCatalog(models),
      FakeModelListManager(repo, availability, models.toSet()),
      availability,
      pack,
      CoroutineScope(dispatcher),
      dispatcher,
    )

  private fun clear(vm: SettingsViewModel) {
    val owner = androidx.lifecycle.ViewModelStore()
    owner.put("settings", vm)
    owner.clear()
  }

  @Test
  fun clearingViewModelDuringDownload_keepsDownloading() =
    runTest(dispatcher) {
      val vm = packVm()
      vm.onDownloadPack()
      runCurrent()
      advanceTimeBy(150)
      runCurrent()
      assertEquals(PackState.Downloading(25), pack.state.first())
      clear(vm)
      advanceUntilIdle()
      assertEquals(PackState.Downloaded, pack.state.first())
    }

  @Test
  fun newViewModelAfterLeaving_showsProgressThenResult() =
    runTest(dispatcher) {
      val first = packVm()
      first.onDownloadPack()
      runCurrent()
      advanceTimeBy(150)
      runCurrent()
      clear(first)
      val second = packVm()
      runCurrent()
      assertEquals(PackState.Downloading(25), second.state.value.prefs.pack)
      advanceUntilIdle()
      assertEquals(PackState.Downloaded, second.state.value.prefs.pack)
    }

  @Test
  fun clearingViewModelDuringDelete_stillDeletes() =
    runTest(dispatcher) {
      val vm = packVm()
      vm.onDownloadPack()
      advanceUntilIdle()
      vm.onDeletePack()
      clear(vm)
      advanceUntilIdle()
      assertEquals(PackState.NotDownloaded, pack.state.first())
    }

  @Test
  fun pack_wifiRequiredAndFailed() =
    runTest(dispatcher) {
      val vm = vm()
      pack.wifiAvailable = false
      vm.onDownloadPack()
      advanceUntilIdle()
      assertEquals(PackState.WifiRequired, vm.state.value.prefs.pack)
      pack.wifiAvailable = true
      pack.failAt = 50
      vm.onDownloadPack()
      advanceUntilIdle()
      assertEquals(PackState.Failed, vm.state.value.prefs.pack)
    }

  @Test
  fun catalogFailure_keepsStoredDefault() =
    runTest(dispatcher) {
      val vm =
        SettingsViewModel(
          store,
          checker,
          history,
          repo,
          object : io.github.minhhoang2608.devcaption.domain.ModelCatalog {
            override suspend fun freeModels(): List<String> = error("offline")

            override suspend fun allModelIds(): Set<String>? = null
          },
          FakeModelListManager(repo, availability),
          availability,
          pack,
          CoroutineScope(dispatcher),
          dispatcher,
        )
      vm.loadCatalog()
      advanceUntilIdle()
      assertEquals(
        listOf(repo.settings.first().models.first()),
        vm.state.value.prefs.selectedModels,
      )
      assertTrue(vm.state.value.prefs.catalogModels.isEmpty())
    }

  private val sx = KeyService.SONIOX
  private val sonioxKey = "sx-secret-1234567890wxyz"

  @Test
  fun sonioxSection_startsWithoutKey_thenShowsMaskedOnlyAfterSave() =
    runTest(dispatcher) {
      val vm = vm()
      assertNull(vm.section(sx).masked)
      vm.onInputChange(sx, sonioxKey)
      vm.onSave(sx)
      advanceUntilIdle()
      assertEquals(
        io.github.minhhoang2608.devcaption.domain.maskKey(sonioxKey),
        vm.section(sx).masked,
      )
      assertEquals("", vm.section(sx).input)
      assertFalse(vm.state.value.toString().contains(sonioxKey))
    }

  @Test
  fun sonioxCheck_mapsEveryResult() =
    runTest(dispatcher) {
      store.save(sx, sonioxKey)
      val vm = vm()
      val cases =
        mapOf<KeyCheckResult, CheckUi>(
          KeyCheckResult.Valid to CheckUi.Valid,
          KeyCheckResult.Invalid to CheckUi.Invalid,
          KeyCheckResult.NoNetwork to CheckUi.NoNetwork,
          KeyCheckResult.Other("x", 500) to CheckUi.Other(500, "x"),
        )
      cases.forEach { (r, ui) ->
        checker.perService[sx] = r
        vm.onCheck(sx)
        advanceUntilIdle()
        assertEquals(ui, vm.section(sx).result)
      }
      assertEquals(List(cases.size) { sx }, checker.checked)
    }

  @Test
  fun speechSource_defaultsToAuto_andSelectionUpdatesRepository() =
    runTest(dispatcher) {
      val vm = vm()
      assertEquals(SpeechSource.AUTO, vm.state.value.prefs.speechSource)
      SpeechSource.entries.reversed().forEach {
        vm.onSpeechSource(it)
        advanceUntilIdle()
        assertEquals(it, repo.settings.first().speechSource)
        assertEquals(it, vm.state.value.prefs.speechSource)
      }
    }

  @Test
  fun soniox_doesNotAffectOtherRows() =
    runTest(dispatcher) {
      val vm = vm()
      val before = vm.section(or) to vm.section(dg)
      vm.onInputChange(sx, sonioxKey)
      vm.onSave(sx)
      advanceUntilIdle()
      vm.onCheck(sx)
      advanceUntilIdle()
      assertEquals(before, vm.section(or) to vm.section(dg))
    }

  @Test
  fun uiState_toString_neverContainsSonioxKey() =
    runTest(dispatcher) {
      val vm = vm()
      vm.onInputChange(sx, sonioxKey)
      assertFalse(vm.state.value.toString().contains(sonioxKey))
      vm.onSave(sx)
      advanceUntilIdle()
      assertFalse(vm.state.value.toString().contains(sonioxKey))
    }

  @Test
  fun showLatency_followsRepo() =
    runTest(dispatcher) {
      val vm = vm()
      assertFalse(vm.state.value.prefs.showLatency)
      vm.onShowLatency(true)
      advanceUntilIdle()
      assertTrue(repo.settings.first().showLatency)
      assertTrue(vm.state.value.prefs.showLatency)
    }

  @Test
  fun dailyCap_keepsTheStoredValueNextToTheTypedText() =
    runTest(dispatcher) {
      val vm = vm()
      vm.onDailyCapInput("500")
      advanceUntilIdle()
      vm.onDailyCapInput("")
      advanceUntilIdle()
      assertEquals(500, vm.state.value.prefs.dailyCap)
      assertEquals("", vm.state.value.prefs.dailyCapInput)
    }

  @Test
  fun dailyResetTime_isMidnightUtcOnTheLocalClock() {
    val now = Instant.parse("2026-12-23T18:30:00Z")
    assertEquals("7:00", dailyResetTime(ZoneId.of("Asia/Ho_Chi_Minh"), now))
    assertEquals("0:00", dailyResetTime(ZoneOffset.UTC, now))
  }

  private fun bottomOfSettings(copied: MutableList<String>, calls: suspend () -> Int?) =
    SettingsViewModel(
      store,
      checker,
      history,
      repo,
      FakeModelCatalog(models),
      FakeModelListManager(repo, availability, models.toSet()),
      availability,
      pack,
      CoroutineScope(dispatcher),
      dispatcher,
      clipboard = { copied += it },
      readCallsToday = calls,
      versionLine = "DevCaption 1.0.0-rc.7 (8)",
    )

  @Test
  fun copyVersion_copiesTheShownLine_andSendsTheEvent() =
    runTest(dispatcher) {
      val copied = mutableListOf<String>()
      val vm = bottomOfSettings(copied) { null }
      assertEquals("DevCaption 1.0.0-rc.7 (8)", vm.state.value.versionLine)
      vm.onCopyVersion()
      assertEquals(listOf("DevCaption 1.0.0-rc.7 (8)"), copied)
      assertEquals(SettingsEvent.VersionCopied, vm.events.first())
    }

  @Test
  fun callsToday_isReadAgainOnEachRefresh_andHiddenWhenItFails() =
    runTest(dispatcher) {
      var calls: Int? = 3
      val vm = bottomOfSettings(mutableListOf()) { calls ?: error("db closed") }
      vm.refreshCallsToday()
      advanceUntilIdle()
      assertEquals(3, vm.state.value.callsToday)
      calls = 4
      vm.refreshCallsToday()
      advanceUntilIdle()
      assertEquals(4, vm.state.value.callsToday)
      calls = null
      vm.refreshCallsToday()
      advanceUntilIdle()
      assertNull(vm.state.value.callsToday)
    }

  private fun TestScope.vmWithLatency(lines: List<String>, copied: MutableList<String>) =
    SettingsViewModel(
        store,
        checker,
        history,
        repo,
        FakeModelCatalog(models),
        FakeModelListManager(repo, availability, models.toSet()),
        availability,
        pack,
        CoroutineScope(dispatcher),
        dispatcher,
        latencyLines = { lines },
        clipboard = { copied += it },
      )
      .also { advanceUntilIdle() }

  @Test
  fun copyLatencyLog_copiesLinesOldestFirst_andReportsCount() =
    runTest(dispatcher) {
      val copied = mutableListOf<String>()
      val vm = vmWithLatency(listOf("10:00:01 card=1", "10:00:02 card=2"), copied)
      assertNull(vm.state.value.prefs.latencyCopiedLines)
      vm.onCopyLatencyLog()
      assertEquals(listOf("10:00:01 card=1\n10:00:02 card=2"), copied)
      assertEquals(2, vm.state.value.prefs.latencyCopiedLines)
    }

  @Test
  fun copyLatencyLog_withNoLines_copiesNothing_andReportsZero() =
    runTest(dispatcher) {
      val copied = mutableListOf<String>()
      val vm = vmWithLatency(emptyList(), copied)
      vm.onCopyLatencyLog()
      assertTrue(copied.isEmpty())
      assertEquals(0, vm.state.value.prefs.latencyCopiedLines)
    }

  @Test
  fun visionAi_followsConsent_andDenyBlocksUpload() =
    runTest(dispatcher) {
      val vm = vm()
      assertFalse(vm.state.value.prefs.visionAi)
      vm.onVisionAi(true)
      advanceUntilIdle()
      assertTrue(vm.state.value.prefs.visionAi)
      assertEquals(VisionAiConsent.ALLOWED, repo.settings.first().visionAiConsent)
      vm.onVisionAi(false)
      advanceUntilIdle()
      assertFalse(vm.state.value.prefs.visionAi)
      val s = repo.settings.first()
      assertEquals(VisionAiConsent.DENIED, s.visionAiConsent)
      assertFalse(ImageUploadPolicy.canSend(s, offlineOnly = false, engineIsMlKit = false))
    }

  @Test
  fun visionCatalog_onlyVisionModels_withoutSelected() =
    runTest(dispatcher) {
      repo.setVisionModel("v1:free")
      repo.setVisionBackupModel("v2:free")
      val vm = vm()
      assertEquals(listOf("v3:free"), vm.state.value.prefs.visionCatalog)
      assertFalse(vm.state.value.prefs.visionCatalog.any { it in models })
    }

  @Test
  fun visionCatalogAdd_setsBackup_neverMain() =
    runTest(dispatcher) {
      repo.setVisionModel("v1:free")
      repo.setVisionBackupModel(null)
      val vm = vm()
      vm.onModelSheet(true)
      vm.onAddCatalogModel("v3:free", ModelListKind.VISION)
      advanceUntilIdle()
      val s = repo.settings.first()
      assertEquals("v1:free", s.visionModel)
      assertEquals("v3:free", s.visionBackupModel)
      assertEquals(listOf("v1:free", "v3:free"), vm.state.value.prefs.models(ModelListKind.VISION))
      // The translate list is another list.
      assertFalse("v3:free" in vm.state.value.prefs.selectedModels)
    }

  @Test
  fun visionMove_swaps_andRemovePromotesTheBackupAndKeepsTheLast() =
    runTest(dispatcher) {
      repo.setVisionModel("v1:free")
      repo.setVisionBackupModel("v2:free")
      val vm = vm()
      fun shown() = vm.state.value.prefs.models(ModelListKind.VISION)
      vm.onMoveModel("v2:free", true, ModelListKind.VISION)
      advanceUntilIdle()
      assertEquals(listOf("v2:free", "v1:free"), shown())
      vm.onMoveModel("v2:free", false, ModelListKind.VISION)
      advanceUntilIdle()
      assertEquals(listOf("v1:free", "v2:free"), shown())
      vm.onRemoveModel("v1:free", ModelListKind.VISION)
      advanceUntilIdle()
      assertEquals(listOf("v2:free"), shown())
      vm.onRemoveModel("v2:free", ModelListKind.VISION)
      advanceUntilIdle()
      assertEquals(listOf("v2:free"), shown())
    }

  @Test
  fun addTypedVisionModel_goesToTheVisionList() =
    runTest(dispatcher) {
      repo.setVisionModel("v1:free")
      repo.setVisionBackupModel(null)
      val vm = vm()
      vm.onModelSheet(true)
      vm.onModelIdInput(" openai/gpt-4o-mini ")
      vm.onAddTypedModel(ModelListKind.VISION)
      advanceUntilIdle()
      assertEquals("openai/gpt-4o-mini", repo.settings.first().visionBackupModel)
      assertFalse("openai/gpt-4o-mini" in repo.settings.first().models)
    }

  @Test
  fun addModel_closesTheSheetOnlyWhenTheListChanged() =
    runTest(dispatcher) {
      repo.setModels(listOf("a:free"))
      repo.setVisionModel("v1:free")
      val vm = vm()
      fun prefs() = vm.state.value.prefs
      for ((id, kind) in
        listOf("a:free" to ModelListKind.TRANSLATE, "v1:free" to ModelListKind.VISION)) {
        vm.onModelSheet(true)
        vm.onModelIdInput(id)
        vm.onAddTypedModel(kind)
        advanceUntilIdle()
        assertTrue(prefs().modelSheetOpen)
        assertEquals(ModelAddError.AlreadyInList, prefs().modelAddError)
        assertEquals(id, prefs().modelIdInput)
      }
      vm.onModelIdInput("b:free")
      vm.onAddTypedModel()
      advanceUntilIdle()
      assertFalse(prefs().modelSheetOpen)
      assertEquals(listOf("a:free", "b:free"), prefs().selectedModels)
    }

  @Test
  fun modelSheet_opensClean_andATapAfterItClosedAddsNothing() =
    runTest(dispatcher) {
      repo.setModels(listOf("a:free"))
      val vm = vm()
      vm.onModelSheet(true)
      vm.onModelIdInput("foo/unknown")
      vm.onAddTypedModel()
      advanceUntilIdle()
      vm.onModelSheet(false)
      vm.onModelSheet(true)
      assertEquals("", vm.state.value.prefs.modelIdInput)
      assertNull(vm.state.value.prefs.modelAddError)
      vm.onAddCatalogModel("b:free")
      vm.onAddCatalogModel("c:free")
      advanceUntilIdle()
      vm.onAddCatalogModel("d:free")
      advanceUntilIdle()
      assertEquals(listOf("a:free", "b:free"), vm.state.value.prefs.selectedModels)
    }

  /** A screen opened on the stored data, without the catalog refresh of the model lists. */
  private fun TestScope.opened(
    catalog: ModelCatalog = FakeModelCatalog(models),
    kc: KeyChecker = checker,
  ) =
    SettingsViewModel(
        store,
        kc,
        history,
        repo,
        catalog,
        RealModelListManager(repo, catalog, availability),
        availability,
        pack,
        CoroutineScope(dispatcher),
        dispatcher,
      )
      .also { advanceUntilIdle() }

  @Test
  fun keyStatus_missingThenUncheckedThenValid_andSurvivesANewViewModel() =
    runTest(dispatcher) {
      val vm = opened()
      assertEquals(KeyStatus.MISSING, vm.section(or).status)
      vm.onInputChange(or, fullKey)
      vm.onSave(or)
      advanceUntilIdle()
      assertEquals(KeyStatus.UNCHECKED, vm.section(or).status)
      vm.onCheck(or)
      advanceUntilIdle()
      assertEquals(KeyStatus.VALID, vm.section(or).status)
      assertEquals(KeyStatus.MISSING, vm.section(dg).status)

      val again = opened()
      assertEquals(KeyStatus.VALID, again.section(or).status)
      assertEquals("sk-…abcd", again.section(or).masked)
      assertEquals(listOf(or), checker.checked)
    }

  @Test
  fun openingSettings_showsTheStoredKeyStatus_withoutAnyCheck() =
    runTest(dispatcher) {
      store.save(or, fullKey)
      store.save(dg, "dg-key-1234567890")
      history.record(or, KeyCheckResult.Valid)
      history.record(dg, KeyCheckResult.Invalid)
      val vm = opened()
      assertEquals(KeyStatus.VALID, vm.section(or).status)
      assertEquals(KeyStatus.INVALID, vm.section(dg).status)
      assertEquals(KeyStatus.MISSING, vm.section(KeyService.SONIOX).status)
      assertTrue(checker.checked.isEmpty())
    }

  @Test
  fun closingTheKeySheet_forgetsTheTypedTextAndTheError_andKeepsTheSavedKey() =
    runTest(dispatcher) {
      store.save(or, fullKey)
      checker.result = KeyCheckResult.NoNetwork
      val vm = opened()
      vm.onCheck(or)
      advanceUntilIdle()
      vm.onInputChange(or, "sk-or-v1-newkey9999")
      vm.onKeySheetClosed(or)
      assertEquals("", vm.section(or).input)
      assertNull(vm.section(or).result)
      assertEquals("sk-…abcd", vm.section(or).masked)
      assertEquals(fullKey, store.read(or))
    }

  @Test
  fun keyStatus_rejectedKey_thenNewKeyIsUncheckedAgain() =
    runTest(dispatcher) {
      store.save(or, fullKey)
      checker.result = KeyCheckResult.Invalid
      val vm = opened()
      assertEquals(KeyStatus.UNCHECKED, vm.section(or).status)
      vm.onCheck(or)
      advanceUntilIdle()
      assertEquals(KeyStatus.INVALID, vm.section(or).status)
      vm.onInputChange(or, "sk-or-v1-newkey9999")
      vm.onSave(or)
      advanceUntilIdle()
      assertEquals(KeyStatus.UNCHECKED, vm.section(or).status)
    }

  @Test
  fun keyStatus_checkWithoutAnswer_keepsTheLastOne() =
    runTest(dispatcher) {
      store.save(or, fullKey)
      history.record(or, KeyCheckResult.Valid)
      checker.result = KeyCheckResult.NoNetwork
      val vm = opened()
      vm.onCheck(or)
      advanceUntilIdle()
      assertEquals(CheckUi.NoNetwork, vm.section(or).result)
      assertEquals(KeyStatus.VALID, vm.section(or).status)
    }

  @Test
  fun keyStatus_answerAboutAReplacedKey_isDropped() =
    runTest(dispatcher) {
      store.save(or, fullKey)
      val gate = CompletableDeferred<KeyCheckResult>()
      val vm =
        opened(
          kc =
            object : KeyChecker {
              override suspend fun check(service: KeyService) = gate.await()

              override suspend fun check(service: KeyService, key: String) = gate.await()
            }
        )
      vm.onCheck(or)
      runCurrent()
      vm.onInputChange(or, "sk-or-v1-newkey9999")
      vm.onSave(or)
      advanceUntilIdle()
      gate.complete(KeyCheckResult.Valid)
      advanceUntilIdle()
      assertEquals(KeyStatus.UNCHECKED, vm.section(or).status)
      assertNull(vm.section(or).result)
      assertFalse(vm.section(or).checking)
    }

  @Test
  fun openingLoadsStateWithoutAnyHttpCall() =
    runTest(dispatcher) {
      val server = MockWebServer()
      server.enqueue(MockResponse().setBody("""{"data":[]}"""))
      server.start()
      try {
        val client = OkHttpClient()
        store.save(or, fullKey)
        history.record(or, KeyCheckResult.Valid)
        val vm =
          opened(
            catalog = OpenRouterModelCatalog(client, server.url("/")),
            kc = RealKeyChecker(store, mapOf(or to OpenRouterKeyChecker(client, server.url("/")))),
          )
        assertEquals(KeyStatus.VALID, vm.section(or).status)
        assertEquals("sk-…abcd", vm.section(or).masked)
        assertEquals(repo.settings.first().models, vm.state.value.prefs.selectedModels)
        assertEquals(0, server.requestCount)
      } finally {
        server.shutdown()
      }
    }

  @Test
  fun visionBackup_equalToMain_isRejected() =
    runTest(dispatcher) {
      repo.setVisionModel("v1:free")
      assertFalse(repo.setVisionBackupModel("v1:free"))
    }

  @Test
  fun save_cleansInvisibleCharactersForEveryService() =
    runTest(dispatcher) {
      val vm = vm()
      for (service in KeyService.entries) {
        vm.onInputChange(service, "\uFEFF sk-ab\u200Bcd\u00A0ef\n\t")
        vm.onSave(service)
        advanceUntilIdle()
        assertEquals("sk-abcdef", store.read(service))
      }
    }

  @Test
  fun save_invisibleOnlyInputSavesNothingForEveryService() =
    runTest(dispatcher) {
      val vm = vm()
      for (service in KeyService.entries) {
        vm.onInputChange(service, "\u200B\uFEFF \u00A0\n")
        vm.onSave(service)
        advanceUntilIdle()
        assertFalse(store.hasKey(service))
        assertNull(vm.section(service).masked)
      }
    }
}
