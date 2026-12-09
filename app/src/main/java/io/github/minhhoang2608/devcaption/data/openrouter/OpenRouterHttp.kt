package io.github.minhhoang2608.devcaption.data.openrouter

import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient

/** OkHttp client for OpenRouter with the 6 s whole-call timeout. */
fun openRouterClient(): OkHttpClient =
  OkHttpClient.Builder().callTimeout(6, TimeUnit.SECONDS).build()
