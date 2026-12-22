package io.github.minhhoang2608.devcaption.data.openrouter

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class OpenRouterModelCatalogTest {
  private class MutableClock(var now: Long = 1_000_000L) : Clock() {
    override fun getZone() = ZoneOffset.UTC

    override fun withZone(zone: java.time.ZoneId?) = this

    override fun instant(): Instant = Instant.ofEpochMilli(now)
  }

  private val body =
    """{"data":[{"id":"a/one:free"},{"id":"b/paid"},{"id":"c/two:free"},{"id":"d/three:free"}]}"""
  private val clock = MutableClock()
  private lateinit var server: MockWebServer
  private lateinit var catalog: OpenRouterModelCatalog

  @BeforeEach
  fun start() {
    server = MockWebServer().also { it.start() }
    val client = OkHttpClient.Builder().readTimeout(200, TimeUnit.MILLISECONDS).build()
    catalog = OpenRouterModelCatalog(client, server.url("/api/v1/"), clock)
  }

  @AfterEach
  fun stop() {
    runCatching { server.shutdown() }
  }

  private fun ok() = MockResponse().setBody(body)

  private val expected = listOf("a/one:free", "c/two:free", "d/three:free")
  private val hour = 3_600_000L

  @Test
  fun keepsOnlyFreeModelsInOrder() = runTest {
    server.enqueue(ok())
    assertEquals(expected, catalog.freeModels())
    assertEquals("/api/v1/models", server.takeRequest().path)
  }

  @Test
  fun cachesForTwentyFourHours() = runTest {
    server.enqueue(ok())
    catalog.freeModels()
    clock.now += 23 * hour
    assertEquals(expected, catalog.freeModels())
    assertEquals(1, server.requestCount)
    clock.now += hour // exactly 24 h
    server.enqueue(ok())
    catalog.freeModels()
    assertEquals(2, server.requestCount)
  }

  @Test
  fun failedRefetchReturnsPreviousListAndRetriesNextCall() = runTest {
    server.enqueue(ok())
    catalog.freeModels()
    val failures =
      listOf(
        MockResponse().setResponseCode(500),
        MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START),
        MockResponse().setBody("not json"),
        MockResponse().setBody("""{"data":"oops"}"""),
      )
    for (f in failures) {
      clock.now += 25 * hour
      server.enqueue(f)
      assertEquals(expected, catalog.freeModels())
    }
    assertEquals(5, server.requestCount)
    // failures did not refresh the timestamp: the next call retries right away
    server.enqueue(MockResponse().setBody("""{"data":[{"id":"z:free"}]}"""))
    assertEquals(listOf("z:free"), catalog.freeModels())
    assertEquals(6, server.requestCount)
  }

  @Test
  fun firstFetchFailingGivesEmptyListAndRetries() = runTest {
    server.enqueue(MockResponse().setResponseCode(500))
    assertEquals(emptyList<String>(), catalog.freeModels())
    server.enqueue(ok())
    assertEquals(expected, catalog.freeModels())
  }

  @Test
  fun allModelIdsReturnsEveryIdIncludingPaid() = runTest {
    server.enqueue(ok())
    assertEquals(setOf("a/one:free", "b/paid", "c/two:free", "d/three:free"), catalog.allModelIds())
    assertEquals("/api/v1/models", server.takeRequest().path)
  }

  @Test
  fun allModelIdsIsNullOnFailures() = runTest {
    server.enqueue(MockResponse().setResponseCode(500))
    assertEquals(null, catalog.allModelIds())
    server.enqueue(MockResponse().setBody("not json"))
    assertEquals(null, catalog.allModelIds())
    server.enqueue(MockResponse().setBody("""{"data":"x"}"""))
    assertEquals(null, catalog.allModelIds())
    server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
    assertEquals(null, catalog.allModelIds())
  }

  @Test
  fun freeModelsAndAllIdsShareOneFetch() = runTest {
    server.enqueue(ok())
    catalog.freeModels()
    catalog.allModelIds()
    assertEquals(1, server.requestCount)
  }

  private val visionBody =
    """{"data":[
      {"id":"v/img:free","architecture":{"input_modalities":["text","image"]}},
      {"id":"v/text:free","architecture":{"input_modalities":["text"]}},
      {"id":"v/paid","architecture":{"input_modalities":["text","image"]}},
      {"id":"v/noarch:free"},
      {"id":"v/bad:free","architecture":{"input_modalities":"image"}}]}"""

  @Test
  fun freeVisionModelsKeepsOnlyFreeImageModelsAndFreeModelsIsUnchanged() = runTest {
    server.enqueue(MockResponse().setBody(visionBody))
    assertEquals(listOf("v/img:free"), catalog.freeVisionModels())
    assertEquals(
      listOf("v/img:free", "v/text:free", "v/noarch:free", "v/bad:free"),
      catalog.freeModels(),
    )
    assertEquals(1, server.requestCount)
  }

  @Test
  fun freeVisionModelsFallsBackToStaleCacheAndIsEmptyWithoutOne() = runTest {
    server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))
    assertEquals(emptyList<String>(), catalog.freeVisionModels())
    server.enqueue(MockResponse().setBody(visionBody))
    assertEquals(listOf("v/img:free"), catalog.freeVisionModels())
    clock.now += 25 * hour
    server.enqueue(MockResponse().setResponseCode(500))
    assertEquals(listOf("v/img:free"), catalog.freeVisionModels())
  }
}
