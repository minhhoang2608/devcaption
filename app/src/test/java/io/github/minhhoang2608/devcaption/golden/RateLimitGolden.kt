package io.github.minhhoang2608.devcaption.golden

import io.github.minhhoang2608.devcaption.domain.SlidingWindowRateLimiter
import java.time.Duration
import java.time.Instant
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

fun rateLimitCase(input: JsonObject): JsonObject {
  val limiter =
    SlidingWindowRateLimiter(
      input.getValue("limit").jsonPrimitive.int,
      Duration.ofMillis(input.getValue("windowMs").jsonPrimitive.long),
    )
  val results =
    input.getValue("requestsAtMs").jsonArray.map {
      JsonPrimitive(limiter.tryAcquire(Instant.ofEpochMilli(it.jsonPrimitive.long)))
    }
  return buildJsonObject { put("allowed", JsonArray(results)) }
}
