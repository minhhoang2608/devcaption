package io.github.minhhoang2608.devcaption.golden

import io.github.minhhoang2608.devcaption.domain.ContextPair
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.PromptBuilder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

fun promptCase(input: JsonObject): JsonObject {
  val mode = input.getValue("mode").jsonPrimitive.content
  require(mode == "text" || mode == "live") { "unknown prompt mode: $mode" }
  val direction =
    if (input.getValue("src").jsonPrimitive.content == "en") Direction.EN_VI else Direction.VI_EN
  val keepTerms = input.getValue("keepTerms").jsonPrimitive.booleanOrNull ?: true
  val glossary = input.getValue("glossaryLines").jsonArray.map { it.jsonPrimitive.content }
  val masked = input.getValue("maskedText").jsonPrimitive.content
  val prompt =
    if (mode == "text") {
      PromptBuilder.text(direction, keepTerms, glossary, masked)
    } else {
      val context =
        input.getValue("context").jsonArray.map {
          ContextPair(
            it.jsonObject.getValue("en").jsonPrimitive.content,
            it.jsonObject.getValue("vi").jsonPrimitive.content,
          )
        }
      PromptBuilder.live(direction, keepTerms, glossary, context, masked)
    }
  return JsonObject(
    mapOf(
      "system" to JsonPrimitive(prompt.system),
      "user" to JsonPrimitive(prompt.user),
      "temperature" to JsonPrimitive(prompt.temperature),
    )
  )
}
