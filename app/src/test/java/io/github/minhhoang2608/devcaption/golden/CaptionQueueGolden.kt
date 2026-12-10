package io.github.minhhoang2608.devcaption.golden

import io.github.minhhoang2608.devcaption.domain.CaptionQueue
import io.github.minhhoang2608.devcaption.domain.CaptionQueueEvent
import io.github.minhhoang2608.devcaption.domain.SlidingWindowRateLimiter
import java.time.Duration
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

fun captionQueueCase(input: JsonObject): JsonObject {
  val rate = input["rateLimit"]?.jsonObject
  val limiter =
    SlidingWindowRateLimiter(
      rate?.get("limit")?.jsonPrimitive?.int ?: 18,
      Duration.ofMillis(rate?.get("windowMs")?.jsonPrimitive?.long ?: 60_000),
    )
  val queue = CaptionQueue(limiter)
  val batches =
    input.getValue("events").jsonArray.flatMap { raw ->
      val e = raw.jsonObject
      val at = e.getValue("atMs").jsonPrimitive.long
      val event =
        when (val type = e.getValue("type").jsonPrimitive.content) {
          "final" ->
            CaptionQueueEvent.Final(
              at,
              e["speaker"]?.jsonPrimitive?.intOrNull ?: 0,
              e.getValue("text").jsonPrimitive.content,
            )
          "interim" -> CaptionQueueEvent.Interim(at)
          "utterance_end" -> CaptionQueueEvent.UtteranceEnd(at)
          "stop" -> CaptionQueueEvent.Stop(at)
          else -> error("unknown event type $type")
        }
      queue.onEvent(event)
    }
  return buildJsonObject {
    put(
      "batches",
      JsonArray(
        batches.map { b ->
          buildJsonObject {
            put("flushAtMs", JsonPrimitive(b.flushAtMs))
            put("reason", JsonPrimitive(b.reason.code))
            put("speaker", JsonPrimitive(b.speaker))
            put("sentences", JsonArray(b.sentences.map { JsonPrimitive(it) }))
            put("engine", JsonPrimitive(b.engine.code))
          }
        }
      ),
    )
  }
}
