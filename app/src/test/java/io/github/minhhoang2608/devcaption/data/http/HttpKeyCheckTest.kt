package io.github.minhhoang2608.devcaption.data.http

import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class HttpKeyCheckTest {
  @Test
  fun badHeaderValueIsInvalidWithoutRequest() = runTest {
    val server = MockWebServer().also { it.start() }
    try {
      val result = OkHttpClient().checkKey(server.url("/key"), "Bearer sk-\u200Bsecret")
      assertEquals(KeyCheckResult.Invalid, result)
      assertEquals(0, server.requestCount)
    } finally {
      server.shutdown()
    }
  }
}
