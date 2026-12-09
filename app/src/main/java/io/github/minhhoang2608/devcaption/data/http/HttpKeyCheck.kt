package io.github.minhhoang2608.devcaption.data.http

import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/** GET [url] with one Authorization header and map the status to a [KeyCheckResult]. */
internal suspend fun OkHttpClient.checkKey(url: HttpUrl, authorization: String): KeyCheckResult =
  withContext(Dispatchers.IO) {
    val request = Request.Builder().url(url).get().header("Authorization", authorization).build()
    try {
      newCall(request).execute().use { response ->
        when (val code = response.code) {
          200 -> KeyCheckResult.Valid
          401,
          403 -> KeyCheckResult.Invalid
          else -> KeyCheckResult.Other("HTTP $code", code)
        }
      }
    } catch (e: IOException) {
      KeyCheckResult.NoNetwork
    }
  }
