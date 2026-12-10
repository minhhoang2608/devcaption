package io.github.minhhoang2608.devcaption.ui.settings

import io.github.minhhoang2608.devcaption.data.fake.FakeKeyChecker
import io.github.minhhoang2608.devcaption.data.fake.FakeModelCatalog
import io.github.minhhoang2608.devcaption.data.fake.FakeOfflinePackManager
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.KeyChecker
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.PackState
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import kotlinx.coroutines.CompletableDeferred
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
  private val or = KeyService.OPENROUTER
  private val dg = KeyService.DEEPGRAM
  private val fullKey = "sk-or-v1-xxxxabcd"

  @BeforeEach fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterEach fun tearDown() = Dispatchers.resetMain()

  private val repo = FakeSettingsRepository()
  private val pack = FakeOfflinePackManager(stepMs = 100)
  private val models = listOf("a:free", "b:free", "c:free", "d:free")

  private fun TestScope.vm(kc: KeyChecker = checker) =
    SettingsViewModel(store, kc, repo, FakeModelCatalog(models), pack, dispatcher).also {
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
  fun pickDefaultModel_updatesRepoAndState() =
    runTest(dispatcher) {
      repo.setModels(listOf("a:free"))
      val vm = vm()
      vm.onDefaultModel("b:free")
      advanceUntilIdle()
      assertEquals(listOf("b:free", "a:free"), repo.settings.first().models)
      assertEquals("b:free", vm.state.value.prefs.defaultModel)
      assertEquals(listOf("a:free", "c:free", "d:free"), vm.state.value.prefs.fallbackModels)
    }

  @Test
  fun moveFallback_swapsAndPersists_edgesAreNoOps() =
    runTest(dispatcher) {
      repo.setModels(listOf("a:free"))
      val vm = vm()
      assertEquals(listOf("b:free", "c:free", "d:free"), vm.state.value.prefs.fallbackModels)
      vm.onMoveFallback(0, true)
      vm.onMoveFallback(2, false)
      advanceUntilIdle()
      assertEquals(listOf("a:free"), repo.settings.first().models)
      vm.onMoveFallback(0, false)
      advanceUntilIdle()
      assertEquals(listOf("c:free", "b:free", "d:free"), repo.settings.first().models.drop(1))
      assertEquals(listOf("c:free", "b:free", "d:free"), vm.state.value.prefs.fallbackModels)
      vm.onMoveFallback(1, true)
      advanceUntilIdle()
      assertEquals(listOf("b:free", "c:free", "d:free"), vm.state.value.prefs.fallbackModels)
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
          repo,
          object : io.github.minhhoang2608.devcaption.domain.ModelCatalog {
            override suspend fun freeModels(): List<String> = error("offline")

            override suspend fun allModelIds(): Set<String>? = null
          },
          pack,
          dispatcher,
        )
      advanceUntilIdle()
      assertEquals(listOf(repo.settings.first().models.first()), vm.state.value.prefs.models)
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
}
