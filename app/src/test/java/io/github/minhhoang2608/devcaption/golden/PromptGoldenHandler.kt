package io.github.minhhoang2608.devcaption.golden

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.PromptBuilder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assumptions

fun promptCase(input: JsonObject): JsonObject {
  val mode = input.getValue("mode").jsonPrimitive.content
  if (mode != "text") {
    Assumptions.abort<Unit>("live prompt is handled by the live-prompt ticket")
  }
  val direction =
    if (input.getValue("src").jsonPrimitive.content == "en") Direction.EN_VI else Direction.VI_EN
  val prompt =
    PromptBuilder.text(
      direction = direction,
      keepTerms = input.getValue("keepTerms").jsonPrimitive.booleanOrNull ?: true,
      glossaryLines = input.getValue("glossaryLines").jsonArray.map { it.jsonPrimitive.content },
      maskedText = input.getValue("maskedText").jsonPrimitive.content,
    )
  return JsonObject(
    mapOf(
      "system" to JsonPrimitive(prompt.system),
      "user" to JsonPrimitive(prompt.user),
      "temperature" to JsonPrimitive(prompt.temperature),
    )
  )
}
