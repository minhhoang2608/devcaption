package io.github.minhhoang2608.devcaption.data.soniox

import io.github.minhhoang2608.devcaption.data.http.KeyCheckerContract
import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.ServiceKeyChecker
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class SonioxKeyCheckerTest :
  KeyCheckerContract("/v1/files?limit=1", "Bearer sx-secret", "sx-secret") {
  override val passThroughCodes = listOf(500, 429)

  override fun checker(client: OkHttpClient, server: MockWebServer): ServiceKeyChecker =
    SonioxKeyChecker(client, server.url("/v1/"))

  @Test
  fun status402IsOutOfCredit() = runTest {
    server.enqueue(MockResponse().setResponseCode(402))
    val c = checker(client, server)
    val r = c.check("sx-secret")
    assertEquals(KeyCheckResult.Other("Hết tín dụng Soniox", 402), r)
    assertFalse(r.toString().contains("sx-secret"))
    assertFalse(c.toString().contains("sx-secret"))
  }
}
