package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeTranslateEngine
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryRecordingTranslateEngineTest {
  private val clock = Clock.fixed(Instant.ofEpochMilli(1_700_000_000_000), ZoneOffset.UTC)
  private val text = "The deployment failed on staging."

  private suspend fun HistoryRepository.items() = observe("", false).first()

  @Test
  fun storesSuccessfulTranslationWithLabelAndClockTime() = runTest {
    val repo = FakeHistoryRepository()
    val delegate = FakeTranslateEngine()
    val result =
      HistoryRecordingTranslateEngine(delegate, repo, clock).translate(text, Direction.EN_VI)
    val item = repo.items().single()
    assertEquals(delegate.translate(text, Direction.EN_VI).copy(historyId = item.id), result)
    assertEquals(text, item.source)
    assertEquals("Triển khai thất bại trên staging.", item.result)
    assertEquals(Direction.EN_VI, item.direction)
    assertEquals("OpenRouter · free", item.engine)
    assertEquals(false, item.favorite)
    assertEquals(1_700_000_000_000, item.createdAt)
  }

  @Test
  fun storesMlKitLabel() = runTest {
    val repo = FakeHistoryRepository()
    HistoryRecordingTranslateEngine(FakeTranslateEngine(TranslationSource.MLKIT), repo, clock)
      .translate(text, Direction.EN_VI)
    assertEquals("ML Kit · offline", repo.items().single().engine)
  }

  @Test
  fun storesViEnDirection() = runTest {
    val repo = FakeHistoryRepository()
    HistoryRecordingTranslateEngine(FakeTranslateEngine(), repo, clock)
      .translate("Bản build bị lỗi.", Direction.VI_EN)
    assertEquals(Direction.VI_EN, repo.items().single().direction)
  }

  @Test
  fun delegateFailureStoresNothingAndPropagates() = runTest {
    val repo = FakeHistoryRepository()
    val delegate = FakeTranslateEngine().apply { failWith(TranslateError.Timeout) }
    assertThrows(TranslateError.Timeout::class.java) {
      kotlinx.coroutines.runBlocking {
        HistoryRecordingTranslateEngine(delegate, repo, clock).translate(text, Direction.EN_VI)
      }
    }
    assertTrue(repo.items().isEmpty())
  }

  private class ThrowingRepo(private val error: Throwable) : HistoryRepository {
    override suspend fun add(item: HistoryItem): Long = throw error

    override fun observe(query: String, favoritesOnly: Boolean) =
      kotlinx.coroutines.flow.flowOf(emptyList<HistoryItem>())

    override suspend fun setFavorite(id: Long, favorite: Boolean) = false

    override suspend fun restore(item: HistoryItem) = Unit

    override suspend fun delete(id: Long) = Unit
  }

  @Test
  fun historyWriteFailureDoesNotChangeResult() = runTest {
    val delegate = FakeTranslateEngine().apply { warning = TranslateWarning.entries.first() }
    val result =
      HistoryRecordingTranslateEngine(delegate, ThrowingRepo(IllegalStateException("db")), clock)
        .translate(text, Direction.EN_VI)
    assertEquals(delegate.translate(text, Direction.EN_VI), result)
    assertEquals(null, result.historyId)
  }

  @Test
  fun cancellationDuringWriteIsRethrown() = runTest {
    val engine =
      HistoryRecordingTranslateEngine(
        FakeTranslateEngine(),
        ThrowingRepo(CancellationException("cancelled")),
        clock,
      )
    assertThrows(CancellationException::class.java) {
      kotlinx.coroutines.runBlocking { engine.translate(text, Direction.EN_VI) }
    }
  }
}
