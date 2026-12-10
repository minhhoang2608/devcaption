package io.github.minhhoang2608.devcaption.data.soniox

import io.github.minhhoang2608.devcaption.data.http.checkKey
import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.ServiceKeyChecker
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

const val SONIOX_BASE_URL = "https://api.soniox.com/v1/"

/** `GET files?limit=1` with a Bearer header: cheap, no side effects, no billed stream. */
class SonioxKeyChecker(
  private val client: OkHttpClient,
  private val baseUrl: HttpUrl = SONIOX_BASE_URL.toHttpUrl(),
) : ServiceKeyChecker {
  override suspend fun check(key: String): KeyCheckResult {
    val url = baseUrl.resolve("files")!!.newBuilder().addQueryParameter("limit", "1").build()
    val result = client.checkKey(url, "Bearer $key")
    return if (result is KeyCheckResult.Other && result.code == 402) {
      KeyCheckResult.Other("Hết tín dụng Soniox", 402)
    } else result
  }

  override fun toString() = "SonioxKeyChecker"
}
