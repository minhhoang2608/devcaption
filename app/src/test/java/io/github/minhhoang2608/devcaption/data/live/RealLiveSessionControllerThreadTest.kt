package io.github.minhhoang2608.devcaption.data.live

import io.github.minhhoang2608.devcaption.data.audio.AudioSource
import io.github.minhhoang2608.devcaption.data.fake.FakeLiveTranslator
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.LiveServiceLauncher
import io.github.minhhoang2608.devcaption.domain.SpeechEngine
import io.github.minhhoang2608.devcaption.domain.SpeechEvent
import java.time.Clock
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Real threads: stop() and showHidden() arrive from another thread than the session's scope. */
class RealLiveSessionControllerThreadTest {
  private class Speech : SpeechEngine {
    override fun events(audio: Flow<ByteArray>): Flow<SpeechEvent> = flow {
      var n = 0
      while (true) {
        delay(1)
        emit(SpeechEvent.Interim("hello $n", 0))
        if (n % 3 == 2) emit(SpeechEvent.Final("hello $n.", 0))
        n++
      }
    }

    override fun close() {}
  }

  private class Launcher : LiveServiceLauncher {
    override fun startService() {}

    override fun stopService() {}
  }

  private fun withRig(block: suspend (RealLiveSessionController) -> Unit) {
    val executor = Executors.newSingleThreadExecutor { Thread(it, "live") }
    val scope = CoroutineScope(SupervisorJob() + executor.asCoroutineDispatcher())
    val threads = ConcurrentLinkedQueue<String>()
    val translator =
      object : io.github.minhhoang2608.devcaption.domain.LiveTranslator {
        val inner = FakeLiveTranslator()

        override suspend fun translate(
          batch: io.github.minhhoang2608.devcaption.domain.CaptionBatch,
          context: io.github.minhhoang2608.devcaption.domain.LiveContext,
        ): io.github.minhhoang2608.devcaption.domain.LiveTranslation {
          delay(2)
          return inner.translate(batch, context)
        }
      }
    val c =
      RealLiveSessionController(
        object : AudioSource {
          override fun frames(): Flow<ByteArray> = emptyFlow()
        },
        { Speech() },
        translator,
        FakeRateLimiter(),
        Launcher(),
        scope,
        FakeUsageCounter(),
        Clock.systemUTC(),
        FakeSettingsRepository(),
        {
          threads += Thread.currentThread().name.substringBefore(" @")
          System.nanoTime() / 1_000_000
        },
      )
    try {
      runBlocking {
        withTimeout(20_000) { block(c) }
        // Names are read after the block, once the run is over.
        val seen = threads.toSet()
        assertTrue(seen.isNotEmpty())
        assertEquals(setOf("live"), seen)
      }
    } finally {
      scope.cancel()
      executor.shutdownNow()
    }
  }

  @Test
  fun stopFromAnotherThread_runsTeardownOnTheScopeThread() = withRig { c ->
    c.start()
    delay(100)
    val number = c.sessionNumber.value
    withContext(Dispatchers.Default) {
      c.showHidden(0, 0)
      c.stop()
    }
    c.sessionCaptions(number).last()
  }

  @Test
  fun stopWhileEventsAreHandled_savesTheLastCardExactlyOnce() {
    repeat(30) {
      withRig { c ->
        c.start()
        delay(20)
        val number = c.sessionNumber.value
        val list: List<Caption> =
          withContext(Dispatchers.Default) {
            c.stop()
            c.sessionCaptions(number).last()
          }
        val ids = list.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(list.none { it.isInterim })
      }
    }
  }
}
