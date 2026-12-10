package io.github.minhhoang2608.devcaption.ui.keys

import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.domain.KeyService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class KeyGateViewModelTest {
  @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @After fun tearDown() = Dispatchers.resetMain()

  private val translate = setOf(KeyService.OPENROUTER)
  private val live = setOf(KeyService.OPENROUTER, KeyService.DEEPGRAM)

  @Test
  fun noKeys_missingOpenRouter() {
    val vm = KeyGateViewModel(InMemoryKeyStore(), translate)
    assertEquals(KeyGateState.Missing(translate), vm.state.value)
  }

  @Test
  fun openRouterSaved_ready() {
    val vm =
      KeyGateViewModel(InMemoryKeyStore(mapOf(KeyService.OPENROUTER to "sk-1234567")), translate)
    assertEquals(KeyGateState.Ready, vm.state.value)
  }

  @Test
  fun live_onlyOpenRouter_missingDeepgram() {
    val vm = KeyGateViewModel(InMemoryKeyStore(mapOf(KeyService.OPENROUTER to "sk-1234567")), live)
    assertEquals(KeyGateState.Missing(setOf(KeyService.DEEPGRAM)), vm.state.value)
  }

  @Test
  fun refresh_followsSaveAndDelete() = runTest {
    val store = InMemoryKeyStore()
    val vm = KeyGateViewModel(store, translate)
    store.save(KeyService.OPENROUTER, "sk-1234567")
    vm.refresh()
    assertEquals(KeyGateState.Ready, vm.state.value)
    store.delete(KeyService.OPENROUTER)
    vm.refresh()
    assertEquals(KeyGateState.Missing(translate), vm.state.value)
  }
}
