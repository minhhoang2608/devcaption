package io.github.minhhoang2608.devcaption.domain.image

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** Turns a raw AI reply into safe blocks, or null when the reply cannot be used. */
object LayoutParser {
  fun parse(reply: String, lines: List<RecognizedLine>): List<ImageBlock>? {
    val start = reply.indexOf('{')
    val end = reply.lastIndexOf('}')
    if (start < 0 || end <= start) return null
    val root: JsonElement =
      try {
        Json.parseToJsonElement(reply.substring(start, end + 1))
      } catch (_: Exception) {
        return null
      }
    val blocks = (root as? JsonObject)?.get("blocks") as? JsonArray ?: return null
    // No block at all means the model gave no layout; the caller uses the simple one.
    if (blocks.isEmpty()) return null
    return LayoutValidator.validate(blocks, lines)
  }
}
