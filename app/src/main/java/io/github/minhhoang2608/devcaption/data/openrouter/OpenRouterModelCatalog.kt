package io.github.minhhoang2608.devcaption.data.openrouter

import io.github.minhhoang2608.devcaption.domain.ModelCatalog
import java.io.IOException
import java.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/** Free (`:free`) OpenRouter models from `GET /models`, cached in memory for 24 hours. */
class OpenRouterModelCatalog(
  private val client: OkHttpClient,
  private val baseUrl: HttpUrl = OPENROUTER_BASE_URL.toHttpUrl(),
  private val clock: Clock = Clock.systemUTC(),
) : ModelCatalog {
  private val mutex = Mutex()
  private var cached: List<String>? = null
  private var fetchedAt = 0L

  override suspend fun freeModels(): List<String> =
    mutex.withLock {
      val current = cached
      if (current != null && clock.millis() - fetchedAt < TTL_MS) return current
      val fetched = fetch()
      if (fetched != null) {
        cached = fetched
        fetchedAt = clock.millis()
        fetched
      } else {
        current ?: emptyList()
      }
    }

  // The full lookup comes with the model-availability ticket; null means "could not load".
  override suspend fun allModelIds(): Set<String>? = null

  private suspend fun fetch(): List<String>? =
    withContext(Dispatchers.IO) {
      val request = Request.Builder().url(baseUrl.resolve("models")!!).get().build()
      try {
        client.newCall(request).execute().use { response ->
          if (!response.isSuccessful) return@use null
          val data = Json.parseToJsonElement(response.body!!.string()).jsonObject["data"]
          (data as? JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.get("id")?.jsonPrimitive?.content }
            ?.filter { it.endsWith(":free") }
        }
      } catch (e: IOException) {
        null
      } catch (e: IllegalArgumentException) {
        null // malformed JSON (SerializationException) or wrong shape
      }
    }

  private companion object {
    const val TTL_MS = 24L * 60 * 60 * 1000
  }
}
