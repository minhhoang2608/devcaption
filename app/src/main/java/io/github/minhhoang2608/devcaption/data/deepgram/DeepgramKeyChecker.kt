package io.github.minhhoang2608.devcaption.data.deepgram

import io.github.minhhoang2608.devcaption.data.http.checkKey
import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.ServiceKeyChecker
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

const val DEEPGRAM_BASE_URL = "https://api.deepgram.com/v1/"

/** `GET /projects` with a Token header. */
class DeepgramKeyChecker(
  private val client: OkHttpClient,
  private val baseUrl: HttpUrl = DEEPGRAM_BASE_URL.toHttpUrl(),
) : ServiceKeyChecker {
  override suspend fun check(key: String): KeyCheckResult =
    client.checkKey(baseUrl.resolve("projects")!!, "Token $key")
}
