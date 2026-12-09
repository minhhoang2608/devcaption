package io.github.minhhoang2608.devcaption.golden

import io.github.minhhoang2608.devcaption.domain.ProtectedSegments
import io.github.minhhoang2608.devcaption.domain.RestoreResult
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

fun protectedSegmentsCase(input: JsonObject): JsonObject =
  when (val op = input["op"]?.jsonPrimitive?.content) {
    "mask" -> {
      val masked = ProtectedSegments.mask(input.getValue("text").jsonPrimitive.content)
      buildJsonObject {
        put("masked", masked.text)
        put("segments", JsonArray(masked.segments.map(::JsonPrimitive)))
      }
    }
    "restore" -> {
      val segments = input.getValue("segments").jsonArray.map { it.jsonPrimitive.content }
      when (
        val result =
          ProtectedSegments.restore(input.getValue("translated").jsonPrimitive.content, segments)
      ) {
        is RestoreResult.Ok -> buildJsonObject { put("text", result.text) }
        is RestoreResult.Invalid -> buildJsonObject { put("error", result.error.code) }
      }
    }
    else -> error("unknown protected-segments op: $op")
  }
