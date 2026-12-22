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
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/** OpenRouter model ids from `GET /models` (no key needed), cached in memory for 24 hours. */
class OpenRouterModelCatalog(
  private val client: OkHttpClient,
  private val baseUrl: HttpUrl = OPENROUTER_BASE_URL.toHttpUrl(),
  private val clock: Clock = Clock.systemUTC(),
) : ModelCatalog {
  private val mutex = Mutex()
  private var cached: List<CatalogModel>? = null
  private var fetchedAt = 0L

  override suspend fun freeModels(): List<String> =
    mutex.withLock {
      val current = cached
      if (current != null && clock.millis() - fetchedAt < TTL_MS) return current.filterFree()
      val fetched = fetch()
      if (fetched != null) {
        cached = fetched
        fetchedAt = clock.millis()
        fetched.filterFree()
      } else {
        current?.filterFree() ?: emptyList()
      }
    }

  /** Every listed id (free or paid); null when the list could not be loaded. */
  override suspend fun allModelIds(): Set<String>? =
    mutex.withLock {
      val current = cached
      if (current != null && clock.millis() - fetchedAt < TTL_MS)
        return current.map { it.id }.toSet()
      val fetched = fetch() ?: return null
      cached = fetched
      fetchedAt = clock.millis()
      fetched.map { it.id }.toSet()
    }

  private fun List<CatalogModel>.filterFree() = filter { it.id.endsWith(":free") }.map { it.id }

  override suspend fun freeVisionModels(): List<String> =
    mutex.withLock {
      val current = cached
      val list =
        if (current != null && clock.millis() - fetchedAt < TTL_MS) current
        else
          fetch()?.also {
            cached = it
            fetchedAt = clock.millis()
          } ?: current
      list?.filter { it.id.endsWith(":free") && it.acceptsImage }?.map { it.id } ?: emptyList()
    }

  private data class CatalogModel(val id: String, val acceptsImage: Boolean)

  private suspend fun fetch(): List<CatalogModel>? =
    withContext(Dispatchers.IO) {
      val request = Request.Builder().url(baseUrl.resolve("models")!!).get().build()
      try {
        client.newCall(request).execute().use { response ->
          if (!response.isSuccessful) return@use null
          val data = Json.parseToJsonElement(response.body!!.string()).jsonObject["data"]
          (data as? JsonArray)?.mapNotNull {
            val obj = it as? JsonObject ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
            CatalogModel(id, acceptsImage(obj))
          }
        }
      } catch (e: IOException) {
        null
      } catch (e: IllegalArgumentException) {
        null // malformed JSON (SerializationException) or wrong shape
      }
    }

  /** True when `architecture.input_modalities` lists "image"; any other shape counts as false. */
  private fun acceptsImage(model: JsonObject): Boolean =
    ((model["architecture"] as? JsonObject)?.get("input_modalities") as? JsonArray)?.any {
      (it as? JsonPrimitive)?.contentOrNull == "image"
    } ?: false

  private companion object {
    const val TTL_MS = 24L * 60 * 60 * 1000
  }
}
