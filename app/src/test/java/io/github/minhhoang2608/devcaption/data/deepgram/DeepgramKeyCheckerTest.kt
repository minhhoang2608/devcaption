package io.github.minhhoang2608.devcaption.data.deepgram

import io.github.minhhoang2608.devcaption.data.http.KeyCheckerContract
import io.github.minhhoang2608.devcaption.domain.ServiceKeyChecker
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockWebServer

class DeepgramKeyCheckerTest : KeyCheckerContract("/v1/projects", "Token dg-secret", "dg-secret") {
  override fun checker(client: OkHttpClient, server: MockWebServer): ServiceKeyChecker =
    DeepgramKeyChecker(client, server.url("/v1/"))
}
