package io.github.minhhoang2608.devcaption.ui.settings

import io.github.minhhoang2608.devcaption.data.fake.FakeKeyChecker
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.KeyChecker
import io.github.minhhoang2608.devcaption.domain.KeyService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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

  private fun TestScope.vm(kc: KeyChecker = checker) =
    SettingsViewModel(store, kc, dispatcher).also { advanceUntilIdle() }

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
}
