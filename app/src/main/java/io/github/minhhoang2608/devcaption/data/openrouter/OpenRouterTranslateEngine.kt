package io.github.minhhoang2608.devcaption.data.openrouter

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.EmptyResponse
import io.github.minhhoang2608.devcaption.domain.InvalidKey
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStore
import io.github.minhhoang2608.devcaption.domain.ModelNotFound
import io.github.minhhoang2608.devcaption.domain.ModelTranslateEngine
import io.github.minhhoang2608.devcaption.domain.NoCredit
import io.github.minhhoang2608.devcaption.domain.Prompt
import io.github.minhhoang2608.devcaption.domain.PromptBuilder
import io.github.minhhoang2608.devcaption.domain.PromptCompletionEngine
import io.github.minhhoang2608.devcaption.domain.RateLimited
import io.github.minhhoang2608.devcaption.domain.ServerError
import io.github.minhhoang2608.devcaption.domain.SettingsRepository
import io.github.minhhoang2608.devcaption.domain.Timeout
import io.github.minhhoang2608.devcaption.domain.TranslateEngine
import io.github.minhhoang2608.devcaption.domain.TranslateResult
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/** Translates through OpenRouter chat completions. Never logs; never keeps the key in a field. */
class OpenRouterTranslateEngine(
  private val client: OkHttpClient,
  private val keyStore: KeyStore,
  private val settings: SettingsRepository,
  private val baseUrl: HttpUrl = "https://openrouter.ai/api/v1/".toHttpUrl(),
  private val keepTerms: suspend () -> Boolean = { true },
  private val glossaryLines: suspend (String) -> List<String> = { emptyList() },
) : TranslateEngine, ModelTranslateEngine, PromptCompletionEngine {

  /** Models that refused a request with thinking turned off; asked the usual way from then on. */
  private val mustThink: MutableSet<String> = ConcurrentHashMap.newKeySet()

  override suspend fun translate(text: String, direction: Direction): TranslateResult =
    translate(text, direction, settings.settings.first().models.first())

  override suspend fun translate(
    text: String,
    direction: Direction,
    model: String,
  ): TranslateResult {
    val key = keyStore.read(KeyService.OPENROUTER)
    if (key.isNullOrBlank()) throw InvalidKey()
    return complete(PromptBuilder.text(direction, keepTerms(), glossaryLines(text), text), model)
  }

  override suspend fun complete(prompt: Prompt, model: String): TranslateResult {
    val key = keyStore.read(KeyService.OPENROUTER)
    if (key.isNullOrBlank()) throw InvalidKey()
    val turnOffThinking = model !in mustThink
    val first = send(key, prompt, model, turnOffThinking)
    if (turnOffThinking && first.code == 400 && mentionsReasoning(first.body)) {
      // The model cannot answer without thinking: ask again the usual way and remember it, so
      // later calls to this model skip the extra round trip. Not a model failure.
      mustThink += model
      return parse(send(key, prompt, model, turnOffThinking = false), model)
    }
    return parse(first, model)
  }

  private suspend fun send(
    key: String,
    prompt: Prompt,
    model: String,
    turnOffThinking: Boolean,
  ): Reply {
    val body =
      buildJsonObject {
          put("model", model)
          put(
            "messages",
            buildJsonArray {
              add(
                buildJsonObject {
                  put("role", "system")
                  put("content", prompt.system)
                }
              )
              add(
                buildJsonObject {
                  put("role", "user")
                  put("content", prompt.user)
                }
              )
            },
          )
          put("temperature", prompt.temperature)
          put("max_tokens", 2048)
          put("stream", false)
          // Thinking only delays a one-sentence translation and can use up max_tokens before any
          // text arrives. Models without reasoning ignore this field.
          if (turnOffThinking) put("reasoning", buildJsonObject { put("effort", "none") })
        }
        .toString()
    val request =
      Request.Builder()
        .url(baseUrl.newBuilder().addPathSegments("chat/completions").build())
        .header("Authorization", "Bearer $key")
        .header("X-Title", "DevCaption")
        .post(body.toRequestBody("application/json".toMediaType()))
        .build()

    val response =
      try {
        // The 6 s limit is the client's callTimeout (real time, see openRouterClient()). A
        // coroutine withTimeout would fire at once under runTest's virtual time while the
        // network call is still pending.
        client.newCall(request).await()
      } catch (_: InterruptedIOException) {
        throw Timeout()
      } catch (_: IOException) {
        throw ServerError(0)
      }
    return response.use {
      // A body cut off mid-read counts as an empty reply, as before.
      val text =
        try {
          it.body?.string().orEmpty()
        } catch (_: IOException) {
          ""
        }
      Reply(it.code, text)
    }
  }

  /** Status and body of one reply. The body is never logged or put in an exception. */
  private class Reply(val code: Int, val body: String) {
    override fun toString() = "Reply(code=$code)"
  }

  private fun parse(reply: Reply, model: String): TranslateResult {
    when (val code = reply.code) {
      401 -> throw InvalidKey()
      404 -> throw ModelNotFound()
      400 -> throw if (isModelNotFound(reply.body)) ModelNotFound() else ServerError(code)
      402 -> throw NoCredit()
      429 -> throw RateLimited()
      408 -> throw ServerError(code)
      in 500..599 -> throw ServerError(code)
      !in 200..299 -> throw ServerError(code)
    }
    var promptTokens: Int? = null
    var reasoningTokens: Int? = null
    val content =
      try {
        val root = Json.parseToJsonElement(reply.body).jsonObject
        val usage = root["usage"] as? JsonObject
        promptTokens = (usage?.get("prompt_tokens") as? JsonPrimitive)?.intOrNull
        val details = usage?.get("completion_tokens_details") as? JsonObject
        reasoningTokens = (details?.get("reasoning_tokens") as? JsonPrimitive)?.intOrNull
        val message = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject?.get("message")
        // Only `content` is the translation; a separate `reasoning` text is never shown.
        (message?.jsonObject?.get("content") as? JsonPrimitive)?.contentOrNull
      } catch (_: Exception) {
        null
      }
    if (content.isNullOrBlank()) throw EmptyResponse()
    return TranslateResult(
      content.trim(),
      TranslationSource.OPENROUTER,
      model = model,
      promptTokens = promptTokens,
      reasoningTokens = reasoningTokens,
    )
  }

  private suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
    cont.invokeOnCancellation { cancel() }
    enqueue(
      object : Callback {
        override fun onFailure(call: Call, e: IOException) {
          if (cont.isActive) cont.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
          if (cont.isActive) cont.resume(response) else response.close()
        }
      }
    )
  }
}

/**
 * True when a 400 body says the model refused the reasoning setting (for example, a model whose
 * reasoning is mandatory). The body is only classified, never stored or logged.
 */
internal fun mentionsReasoning(body: String): Boolean = "reasoning" in body.lowercase()

private val MODEL_GONE_PHRASES =
  listOf("not found", "not a valid", "invalid model", "does not exist", "no endpoints")

/** Classifies a 400 body only; the body is never stored, logged or put in an exception. */
internal fun isModelNotFound(body: String): Boolean {
  val message =
    try {
      (Json.parseToJsonElement(body).jsonObject["error"]?.jsonObject?.get("message")
          as? JsonPrimitive)
        ?.contentOrNull
    } catch (_: Exception) {
      null
    } ?: body
  val text = message.lowercase()
  return "model" in text && MODEL_GONE_PHRASES.any { it in text }
}
