package io.github.minhhoang2608.devcaption.ui.keys

import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.data.fake.FakeKeyCheckHistory
import io.github.minhhoang2608.devcaption.data.fake.FakeKeyChecker
import io.github.minhhoang2608.devcaption.data.fake.FakeOfflinePackManager
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.KeyChecker
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStore
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.domain.translatesOffline
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class KeyGateViewModelTest {
  @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @After fun tearDown() = Dispatchers.resetMain()

  private val or = KeyService.OPENROUTER
  private val dg = KeyService.DEEPGRAM
  private val translate = setOf(or)
  private val live = setOf(or, dg)
  private val typed = "sk-typed-key-1234"

  private val store = InMemoryKeyStore()
  private val checker = FakeKeyChecker()
  private val history = FakeKeyCheckHistory()
  private val settings = FakeSettingsRepository()
  private val pack = FakeOfflinePackManager()

  private fun vm(
    required: Set<KeyService>,
    store: KeyStore = this.store,
    checker: KeyChecker = this.checker,
    offline: Flow<Boolean> = translatesOffline(settings, pack),
    anyOf: List<KeyService> = emptyList(),
  ) = KeyGateViewModel(store, required, checker, history, offline, anyOf)

  @Test
  fun noKeys_missingOpenRouter() {
    assertEquals(KeyGateState.Missing(translate), vm(translate).state.value)
  }

  @Test
  fun openRouterSaved_ready() {
    val vm = vm(translate, InMemoryKeyStore(mapOf(or to "sk-1234567")))
    assertEquals(KeyGateState.Ready, vm.state.value)
  }

  @Test
  fun live_onlyOpenRouter_missingDeepgram() {
    val vm = vm(live, InMemoryKeyStore(mapOf(or to "sk-1234567")))
    assertEquals(KeyGateState.Missing(setOf(dg)), vm.state.value)
  }

  private val sx = KeyService.SONIOX
  private val speech = listOf(dg, sx)

  @Test
  fun sonioxOnly_withSonioxKey_isReady_withoutDeepgram() {
    val vm = vm(setOf(sx), InMemoryKeyStore(mapOf(sx to "sx-1234567")))
    assertEquals(KeyGateState.Ready, vm.state.value)
  }

  @Test
  fun sonioxOnly_noKey_missingSoniox() {
    assertEquals(KeyGateState.Missing(setOf(sx)), vm(setOf(sx)).state.value)
  }

  @Test
  fun deepgramOnly_withOnlySonioxKey_stillMissingDeepgram() {
    val vm = vm(setOf(dg), InMemoryKeyStore(mapOf(sx to "sx-1234567")))
    assertEquals(KeyGateState.Missing(setOf(dg)), vm.state.value)
  }

  @Test
  fun auto_noSpeechKey_asksForDeepgram() {
    assertEquals(KeyGateState.Missing(setOf(dg)), vm(emptySet(), anyOf = speech).state.value)
  }

  @Test
  fun auto_withOnlySonioxKey_isReady() {
    val vm = vm(emptySet(), InMemoryKeyStore(mapOf(sx to "sx-1234567")), anyOf = speech)
    assertEquals(KeyGateState.Ready, vm.state.value)
  }

  @Test
  fun auto_withDeepgramKey_isReady() {
    val vm = vm(emptySet(), InMemoryKeyStore(mapOf(dg to "dg-1234567")), anyOf = speech)
    assertEquals(KeyGateState.Ready, vm.state.value)
  }

  @Test
  fun auto_savingSonioxInSettings_thenRefresh_isReady() = runTest {
    val vm = vm(emptySet(), anyOf = speech)
    assertEquals(KeyGateState.Missing(setOf(dg)), vm.state.value)
    store.save(sx, "sx-1234567")
    vm.refresh()
    assertEquals(KeyGateState.Ready, vm.state.value)
  }

  @Test
  fun validSonioxKey_isStored_andLiveIsReady() = runTest {
    val vm = vm(setOf(sx))
    vm.saveAndCheck(sx, typed)
    assertEquals(KeyGateState.Ready, vm.state.value)
    assertEquals(typed, store.read(sx))
  }

  @Test
  fun refresh_followsSaveAndDelete() = runTest {
    val vm = vm(translate)
    store.save(or, "sk-1234567")
    vm.refresh()
    assertEquals(KeyGateState.Ready, vm.state.value)
    store.delete(or)
    vm.refresh()
    assertEquals(KeyGateState.Missing(translate), vm.state.value)
  }

  @Test
  fun validKey_isStoredTrimmed_andReady() = runTest {
    val vm = vm(translate)
    vm.saveAndCheck(or, " $typed\n")
    assertEquals(KeyGateState.Ready, vm.state.value)
    assertEquals(typed, store.read(or))
    assertEquals(mapOf(or to true), history.accepted.first())
  }

  @Test
  fun validDeepgramKey_isStored_andLiveIsReady() = runTest {
    store.save(or, "sk-1234567")
    val vm = vm(live)
    vm.saveAndCheck(dg, typed)
    assertEquals(KeyGateState.Ready, vm.state.value)
    assertEquals(typed, store.read(dg))
    assertEquals(listOf(dg), checker.checked)
  }

  @Test
  fun validKey_withAnotherKeyMissing_asksForTheOther() {
    val vm = vm(live)
    vm.saveAndCheck(dg, typed)
    assertEquals(KeyGateState.Missing(setOf(or)), vm.state.value)
  }

  @Test
  fun whileChecking_isSaving_andNothingIsStoredYet() = runTest {
    val answer = CompletableDeferred<KeyCheckResult>()
    var calls = 0
    val slow = checker { _, _ ->
      calls++
      answer.await()
    }
    val vm = vm(translate, checker = slow)
    vm.saveAndCheck(or, typed)
    assertEquals(KeyGateState.Saving(translate, or), vm.state.value)
    assertFalse(store.hasKey(or))
    // A second tap while the first check runs is ignored.
    vm.saveAndCheck(or, "sk-other-key-5678")
    assertEquals(1, calls)
    answer.complete(KeyCheckResult.Valid)
    assertEquals(KeyGateState.Ready, vm.state.value)
    assertEquals(typed, store.read(or))
  }

  @Test
  fun refusedKey_isAnError_keepsTheInput_andSavesNothing() = runTest {
    val messages =
      mapOf(
        KeyCheckResult.Invalid to KeyGateMessage(R.string.key_invalid),
        KeyCheckResult.NoNetwork to KeyGateMessage(R.string.key_no_network),
        KeyCheckResult.Other("HTTP 500", 500) to
          KeyGateMessage(R.string.key_other_error, listOf(500, "HTTP 500")),
        KeyCheckResult.Other("boom") to
          KeyGateMessage(R.string.key_other_error_no_code, listOf("boom")),
      )
    for ((result, message) in messages) {
      checker.result = result
      val vm = vm(translate)
      vm.saveAndCheck(or, " $typed")
      assertEquals(KeyGateState.Error(translate, or, message, " $typed"), vm.state.value)
      assertFalse(store.hasKey(or))
      assertEquals(emptyMap<KeyService, Boolean>(), history.accepted.first())
    }
  }

  @Test
  fun blankKey_isInvalid_withoutACheck() {
    val vm = vm(translate)
    vm.saveAndCheck(or, "  ")
    val message = KeyGateMessage(R.string.key_invalid)
    assertEquals(KeyGateState.Error(translate, or, message, "  "), vm.state.value)
    assertEquals(emptyList<KeyService>(), checker.checked)
  }

  @Test
  fun error_survivesRefresh_andAValidRetryIsReady() {
    checker.result = KeyCheckResult.NoNetwork
    val vm = vm(translate)
    vm.saveAndCheck(or, typed)
    vm.refresh()
    assertEquals(typed, (vm.state.value as KeyGateState.Error).keptInput)
    checker.result = KeyCheckResult.Valid
    vm.saveAndCheck(or, typed)
    assertEquals(KeyGateState.Ready, vm.state.value)
  }

  @Test
  fun error_isForgotten_onceTheKeyIsSavedInSettings() = runTest {
    checker.result = KeyCheckResult.Invalid
    val vm = vm(translate)
    vm.saveAndCheck(or, typed)
    store.save(or, "sk-1234567")
    vm.refresh()
    assertEquals(KeyGateState.Ready, vm.state.value)
    store.delete(or)
    vm.refresh()
    assertEquals(KeyGateState.Missing(translate), vm.state.value)
  }

  @Test
  fun crashingCheckOrStore_isAnErrorWithoutTheKey() {
    val badChecker = checker { _, key -> throw IllegalArgumentException("bad header $key") }
    val badStore =
      object : KeyStore by store {
        override suspend fun save(service: KeyService, key: String) =
          throw IllegalStateException("cannot encrypt $key")
      }
    val expected =
      mapOf(
        vm(translate, checker = badChecker) to "IllegalArgumentException",
        vm(translate, badStore) to "IllegalStateException",
      )
    for ((vm, name) in expected) {
      vm.saveAndCheck(or, typed)
      val message = KeyGateMessage(R.string.key_other_error_no_code, listOf(name))
      assertEquals(KeyGateState.Error(translate, or, message, typed), vm.state.value)
    }
  }

  @Test
  fun offlineOnly_translateIsReady_liveStillNeedsDeepgram() = runTest {
    val translateVm = vm(translate)
    val liveVm = vm(live)
    settings.setOfflineOnly(true)
    assertEquals(KeyGateState.Ready, translateVm.state.value)
    assertEquals(KeyGateState.Missing(setOf(dg)), liveVm.state.value)
    settings.setOfflineOnly(false)
    assertEquals(KeyGateState.Missing(translate), translateVm.state.value)
  }

  @Test
  fun mlKit_translateIsReadyOnlyWithThePack_liveStillNeedsDeepgram() = runTest {
    settings.setTextEngine(TextEngine.MLKIT)
    val translateVm = vm(translate)
    val liveVm = vm(live)
    assertEquals(KeyGateState.Missing(translate), translateVm.state.value)
    pack.download()
    assertEquals(KeyGateState.Ready, translateVm.state.value)
    assertEquals(KeyGateState.Missing(setOf(dg)), liveVm.state.value)
    pack.delete()
    assertEquals(KeyGateState.Missing(translate), translateVm.state.value)
  }

  @Test
  fun packWithoutMlKitChosen_stillNeedsTheKey() = runTest {
    pack.download()
    assertEquals(TextEngine.OPENROUTER, AppSettings().textEngine)
    assertEquals(KeyGateState.Missing(translate), vm(translate).state.value)
  }

  @Test
  fun settingsNotLoadedYet_isLoading_unlessTheKeyIsSaved() = runTest {
    assertEquals(KeyGateState.Loading, vm(translate, offline = emptyFlow()).state.value)
    store.save(or, "sk-1234567")
    assertEquals(KeyGateState.Ready, vm(translate, offline = emptyFlow()).state.value)
    assertEquals(
      KeyGateState.Missing(setOf(dg)),
      vm(live, offline = MutableStateFlow(true)).state.value,
    )
  }

  @Test
  fun input_isKeptAfterAnError_andForgottenOnceTheKeyIsSaved() {
    checker.result = KeyCheckResult.Invalid
    val vm = vm(translate)
    vm.input = typed
    vm.saveAndCheck(or, vm.input)
    vm.refresh()
    assertEquals(typed, vm.input)
    checker.result = KeyCheckResult.Valid
    vm.saveAndCheck(or, vm.input)
    assertEquals("", vm.input)
  }

  @Test
  fun typedKey_neverShowsInAnyStateText() {
    val seen = mutableListOf<String>()
    val slow = CompletableDeferred<KeyCheckResult>()
    val vm = vm(translate, checker = checker { _, _ -> slow.await() })
    vm.saveAndCheck(or, typed)
    seen += vm.state.value.toString()
    slow.complete(KeyCheckResult.Invalid)
    val error = vm.state.value
    assertTrue(error is KeyGateState.Error)
    seen += error.toString()
    assertNull(seen.find { "typed" in it || "1234" in it })
  }

  private fun checker(answer: suspend (KeyService, String) -> KeyCheckResult) =
    object : KeyChecker {
      override suspend fun check(service: KeyService): KeyCheckResult =
        error("the gate checks the typed key only")

      override suspend fun check(service: KeyService, key: String) = answer(service, key)
    }

  private class RecordingChecker : KeyChecker {
    val keys = mutableListOf<String>()

    override suspend fun check(service: KeyService) = KeyCheckResult.Valid

    override suspend fun check(service: KeyService, key: String): KeyCheckResult {
      keys += key
      return KeyCheckResult.Valid
    }
  }

  @Test
  fun saveAndCheck_cleansTypedKeyForEveryService() = runTest {
    for (service in KeyService.entries) {
      val recording = RecordingChecker()
      val keys = InMemoryKeyStore()
      val vm = vm(setOf(service), keys, recording)
      vm.saveAndCheck(service, "\uFEFF sk-ab\u200Bcd\u00A0ef\n\t")
      assertEquals(listOf("sk-abcdef"), recording.keys)
      assertEquals("sk-abcdef", keys.read(service))
    }
  }

  @Test
  fun saveAndCheck_invisibleOnlyKeySavesNothingAndAsksNoChecker() = runTest {
    for (service in KeyService.entries) {
      val recording = RecordingChecker()
      val keys = InMemoryKeyStore()
      val vm = vm(setOf(service), keys, recording)
      vm.saveAndCheck(service, "\u200B\uFEFF \u00A0\n")
      assertTrue(recording.keys.isEmpty())
      assertFalse(keys.hasKey(service))
    }
  }
}
