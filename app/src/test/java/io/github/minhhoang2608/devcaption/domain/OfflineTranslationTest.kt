package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OfflineTranslationTest {
  /** Silent until told, like the real manager while a download is running. */
  private class SilentPack : OfflinePackManager {
    override val state = MutableSharedFlow<PackState>()

    override suspend fun download() = Unit

    override suspend fun delete() = Unit
  }

  private val pack = SilentPack()

  private fun flow(settings: AppSettings): Flow<Boolean> =
    translatesOffline(FakeSettingsRepository(settings), pack)

  @Test
  fun packThatStaysSilentCountsAsNotDownloaded_untilItReports() = runTest {
    val seen = mutableListOf<Boolean>()
    backgroundScope.launch { flow(AppSettings(textEngine = TextEngine.MLKIT)).collect(seen::add) }
    runCurrent()
    assertEquals(emptyList<Boolean>(), seen)
    advanceTimeBy(1_001)
    assertEquals(listOf(false), seen)
    pack.state.emit(PackState.Downloading(50))
    pack.state.emit(PackState.Downloaded)
    runCurrent()
    assertEquals(listOf(false, true), seen)
  }

  @Test
  fun packThatReportsInTimeIsNotOverruledByTheTimeout() = runTest {
    val seen = mutableListOf<Boolean>()
    backgroundScope.launch { flow(AppSettings(textEngine = TextEngine.MLKIT)).collect(seen::add) }
    runCurrent()
    pack.state.emit(PackState.Downloaded)
    advanceTimeBy(5_000)
    assertEquals(listOf(true), seen)
  }

  @Test
  fun offlineOnlyDoesNotWaitForThePack() = runTest {
    val seen = mutableListOf<Boolean>()
    backgroundScope.launch { flow(AppSettings(offlineOnly = true)).collect(seen::add) }
    runCurrent()
    assertEquals(listOf(true), seen)
  }
}
