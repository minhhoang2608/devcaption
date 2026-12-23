package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReconnectingSpeechEngineTest {
  private class Scripted(
    val script: suspend kotlinx.coroutines.flow.FlowCollector<SpeechEvent>.() -> Unit
  ) : SpeechEngine {
    var closed = 0
    val frames = mutableListOf<String>()

    override fun events(audio: Flow<ByteArray>): Flow<SpeechEvent> = flow {
      kotlinx.coroutines.coroutineScope {
        val job = launch { audio.collect { frames += String(it) } }
        try {
          script()
        } finally {
          job.cancel()
        }
      }
    }

    override fun close() {
      closed++
    }
  }

  private val drop: suspend kotlinx.coroutines.flow.FlowCollector<SpeechEvent>.() -> Unit = {
    emit(SpeechEvent.Failed("lost"))
  }

  private fun TestScope.engine(
    times: MutableList<Long>,
    make: (Int) -> Scripted,
  ): ReconnectingSpeechEngine {
    var n = 0
    return ReconnectingSpeechEngine({
      times += currentTime
      make(n++)
    })
  }

  private val neverEnding: Flow<ByteArray> = flow { awaitCancellation() }

  @Test
  fun backoffIs1_3_7ThenEvery8s() = runTest {
    val times = mutableListOf<Long>()
    val e = engine(times) { Scripted(drop) }
    val job = e.events(neverEnding).launchIn(backgroundScope)
    advanceTimeBy(40_000)
    assertEquals(listOf(0L, 1000, 3000, 7000, 15000, 23000, 31000, 39000), times)
    job.cancel()
  }

  @Test
  fun reconnectsAndForwardsEventsWithoutFailed() = runTest {
    val times = mutableListOf<Long>()
    val states = mutableListOf<ConnectionState>()
    val e =
      engine(times) {
        if (it == 0)
          Scripted {
            emit(SpeechEvent.Final("A", 0))
            drop()
          }
        else
          Scripted {
            emit(SpeechEvent.Final("B", 0))
            awaitCancellation()
          }
      }
    val out = mutableListOf<SpeechEvent>()
    val job = e.events(neverEnding).onEach { out += it }.launchIn(backgroundScope)
    advanceTimeBy(500)
    states += e.connection.value
    advanceTimeBy(1000)
    states += e.connection.value
    assertEquals(listOf(ConnectionState.Reconnecting(1), ConnectionState.Connected), states)
    assertEquals(
      listOf(SpeechEvent.Final("A", 0), SpeechEvent.NewConnection, SpeechEvent.Final("B", 0)),
      out,
    )
    job.cancel()
  }

  @Test
  fun utteranceEndIsForwardedAndIsNotAFailure() = runTest {
    val times = mutableListOf<Long>()
    val e =
      engine(times) {
        Scripted {
          emit(SpeechEvent.Final("A.", 0))
          emit(SpeechEvent.UtteranceEnd)
          awaitCancellation()
        }
      }
    val out = mutableListOf<SpeechEvent>()
    val job = e.events(neverEnding).onEach { out += it }.launchIn(backgroundScope)
    advanceTimeBy(5_000)
    assertEquals(listOf(SpeechEvent.Final("A.", 0), SpeechEvent.UtteranceEnd), out)
    assertEquals(listOf(0L), times)
    assertEquals(ConnectionState.Connected, e.connection.value)
    job.cancel()
  }

  @Test
  fun attemptCounterResetsAfterSuccessfulReconnect() = runTest {
    val times = mutableListOf<Long>()
    val e =
      engine(times) {
        when (it) {
          0 -> Scripted(drop)
          1 ->
            Scripted {
              emit(SpeechEvent.Final("B", 0))
              drop()
            }
          else -> Scripted { awaitCancellation() }
        }
      }
    val job = e.events(neverEnding).launchIn(backgroundScope)
    advanceTimeBy(1500)
    assertEquals(ConnectionState.Reconnecting(1), e.connection.value)
    advanceTimeBy(1000) // t=2500: engine 1 started at 1000 and failed on its own
    assertEquals(listOf(0L, 1000, 2000), times.map { it })
    job.cancel()
  }

  @Test
  fun cancelDuringBackoffStopsAttemptsAndClosesInner() = runTest {
    val times = mutableListOf<Long>()
    val made = mutableListOf<Scripted>()
    val e = engine(times) { Scripted(drop).also(made::add) }
    val job = e.events(neverEnding).launchIn(backgroundScope)
    advanceTimeBy(2500)
    job.cancel()
    val count = times.size
    advanceTimeBy(60_000)
    assertEquals(count, times.size)
    assertTrue(made.all { it.closed >= 1 })
  }

  @Test
  fun closeStopsFurtherAttempts() = runTest {
    val times = mutableListOf<Long>()
    val e = engine(times) { Scripted(drop) }
    val job = e.events(neverEnding).launchIn(backgroundScope)
    advanceTimeBy(500)
    e.close()
    advanceTimeBy(60_000)
    assertEquals(1, times.size)
    job.cancel()
  }

  @Test
  fun authAndQuotaFailuresPassThroughWithoutRetry() = runTest {
    for (kind in listOf(SpeechFailureKind.AuthRejected, SpeechFailureKind.QuotaExhausted)) {
      val times = mutableListOf<Long>()
      val e = engine(times) { Scripted { emit(SpeechEvent.Failed("no", kind)) } }
      val out = e.events(neverEnding).toList()
      assertEquals(listOf<SpeechEvent>(SpeechEvent.Failed("no", kind)), out)
      assertEquals(1, times.size)
    }
  }

  @Test
  fun audioEndCompletesFlow() = runTest {
    val times = mutableListOf<Long>()
    val e = engine(times) { Scripted { emit(SpeechEvent.Final("A", 0)) } }
    val out = e.events(flow { emit("x".toByteArray()) }).toList()
    assertEquals(listOf<SpeechEvent>(SpeechEvent.Final("A", 0)), out)
    assertEquals(1, times.size)
  }

  @Test
  fun audioDuringDisconnectIsDropped() = runTest {
    val times = mutableListOf<Long>()
    val made = mutableListOf<Scripted>()
    val e =
      engine(times) { Scripted(if (it == 0) drop else ({ awaitCancellation() })).also(made::add) }
    val audio = flow {
      delay(500)
      emit("lost".toByteArray())
      delay(1000) // t=1500, engine 2 is up since t=1000
      emit("kept".toByteArray())
      awaitCancellation()
    }
    val job = e.events(audio).launchIn(backgroundScope)
    advanceTimeBy(2000)
    assertEquals(listOf("kept"), made[1].frames)
    job.cancel()
  }

  @Test
  fun realDeepgramSocketReconnectsAfterServerClosesNormally() =
    kotlinx.coroutines.runBlocking {
      val server = okhttp3.mockwebserver.MockWebServer().also { it.start() }
      try {
        val second = java.util.concurrent.CompletableFuture<okhttp3.WebSocket>()
        val first =
          object : okhttp3.WebSocketListener() {
            override fun onOpen(webSocket: okhttp3.WebSocket, response: okhttp3.Response) {
              webSocket.close(1000, null) // the server ends the stream while audio is still running
            }
          }
        val again =
          object : okhttp3.WebSocketListener() {
            override fun onOpen(webSocket: okhttp3.WebSocket, response: okhttp3.Response) {
              second.complete(webSocket)
            }
          }
        server.enqueue(okhttp3.mockwebserver.MockResponse().withWebSocketUpgrade(first))
        server.enqueue(okhttp3.mockwebserver.MockResponse().withWebSocketUpgrade(again))
        val keys =
          io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore(
            mapOf(KeyService.DEEPGRAM to "dg-test-key")
          )
        val engine =
          ReconnectingSpeechEngine(
            {
              io.github.minhhoang2608.devcaption.data.deepgram.DeepgramSocket(
                okhttp3.OkHttpClient(),
                keys,
                server.url("/v1/listen"),
              )
            },
            backoffMs = listOf(50),
          )
        val out = java.util.concurrent.LinkedBlockingQueue<SpeechEvent>()
        val job =
          launch(kotlinx.coroutines.Dispatchers.IO) {
            engine.events(flow { awaitCancellation() }).collect { out.add(it) }
          }
        val ws = second.get(10, java.util.concurrent.TimeUnit.SECONDS)
        ws.send(
          io.github.minhhoang2608.devcaption.data.deepgram.results(true, "Back again", listOf(0))
        )
        val event = out.poll(10, java.util.concurrent.TimeUnit.SECONDS)
        assertEquals(SpeechEvent.Final("Back again", 0), event)
        assertEquals(2, server.requestCount)
        engine.close()
        job.cancel()
      } finally {
        server.shutdown()
      }
    }
}
