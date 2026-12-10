package io.github.minhhoang2608.devcaption.data.http

import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.ServiceKeyChecker
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** Shared status mapping and secrecy tests for the two HTTP key checkers. */
abstract class KeyCheckerContract(
  private val path: String,
  private val authHeader: String,
  private val secret: String,
) {
  protected lateinit var server: MockWebServer
  protected val client: OkHttpClient =
    OkHttpClient.Builder().readTimeout(200, TimeUnit.MILLISECONDS).build()

  protected open val passThroughCodes: List<Int> = listOf(500, 429, 402)

  abstract fun checker(client: OkHttpClient, server: MockWebServer): ServiceKeyChecker

  @BeforeEach
  fun start() {
    server = MockWebServer().also { it.start() }
  }

  @AfterEach
  fun stop() {
    runCatching { server.shutdown() }
  }

  private suspend fun checkWith(response: MockResponse): KeyCheckResult {
    server.enqueue(response)
    return checker(client, server).check(secret)
  }

  @Test
  fun status200IsValid() = runTest {
    assertEquals(KeyCheckResult.Valid, checkWith(MockResponse().setResponseCode(200)))
  }

  @Test
  fun status401And403AreInvalid() = runTest {
    for (code in listOf(401, 403)) {
      assertEquals(KeyCheckResult.Invalid, checkWith(MockResponse().setResponseCode(code)))
    }
  }

  @Test
  fun otherStatusesKeepTheCode() = runTest {
    for (code in passThroughCodes) {
      val r = checkWith(MockResponse().setResponseCode(code))
      assertEquals(KeyCheckResult.Other("HTTP $code", code), r)
    }
  }

  @Test
  fun disconnectIsNoNetwork() = runTest {
    val r = checkWith(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
    assertEquals(KeyCheckResult.NoNetwork, r)
  }

  @Test
  fun serverDownIsNoNetwork() = runTest {
    val c = checker(client, server)
    server.shutdown()
    assertEquals(KeyCheckResult.NoNetwork, c.check(secret))
  }

  @Test
  fun readTimeoutIsNoNetwork() = runTest {
    val r = checkWith(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
    assertEquals(KeyCheckResult.NoNetwork, r)
  }

  @Test
  fun sendsOnlyTheAuthHeaderAndNeverLeaksTheKey() = runTest {
    val results = listOf(200, 401, 500).map { checkWith(MockResponse().setResponseCode(it)) }
    repeat(3) {
      val req = server.takeRequest()
      assertEquals("GET", req.method)
      assertEquals(path, req.path)
      assertEquals(authHeader, req.getHeader("Authorization"))
      assertFalse(req.requestUrl.toString().contains(secret))
      assertEquals(0L, req.bodySize)
    }
    results.forEach { assertFalse(it.toString().contains(secret)) }
  }
}
