package io.github.minhhoang2608.devcaption.data.openrouter

import io.github.minhhoang2608.devcaption.data.http.KeyCheckerContract
import io.github.minhhoang2608.devcaption.domain.ServiceKeyChecker
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockWebServer

class OpenRouterKeyCheckerTest :
  KeyCheckerContract("/api/v1/key", "Bearer sk-or-secret", "sk-or-secret") {
  override fun checker(client: OkHttpClient, server: MockWebServer): ServiceKeyChecker =
    OpenRouterKeyChecker(client, server.url("/api/v1/"))
}
