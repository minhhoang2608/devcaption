package io.github.minhhoang2608.devcaption.data.openrouter

import io.github.minhhoang2608.devcaption.data.http.checkKey
import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.ServiceKeyChecker
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

const val OPENROUTER_BASE_URL = "https://openrouter.ai/api/v1/"

/** `GET /key` with a Bearer token. */
class OpenRouterKeyChecker(
  private val client: OkHttpClient,
  private val baseUrl: HttpUrl = OPENROUTER_BASE_URL.toHttpUrl(),
) : ServiceKeyChecker {
  override suspend fun check(key: String): KeyCheckResult =
    client.checkKey(baseUrl.resolve("key")!!, "Bearer $key")
}
