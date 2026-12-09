package io.github.minhhoang2608.devcaption.golden

import io.github.minhhoang2608.devcaption.domain.GlossaryApplier
import io.github.minhhoang2608.devcaption.domain.GlossaryEntry
import io.github.minhhoang2608.devcaption.domain.OfflineTerm
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private fun entries(input: JsonObject): List<GlossaryEntry> =
  input["glossary"]?.jsonArray.orEmpty().mapIndexed { i, e ->
    val o = e.jsonObject
    GlossaryEntry(
      id = i + 1L,
      term = o.getValue("term").jsonPrimitive.content,
      translation = o.getValue("translation").jsonPrimitive.content,
      keepEnglish = o["keepEnglish"]?.jsonPrimitive?.booleanOrNull ?: false,
    )
  }

fun glossaryCase(input: JsonObject): JsonObject {
  val text = input["text"]?.jsonPrimitive?.content.orEmpty()
  return when (val op = input.getValue("op").jsonPrimitive.content) {
    "match" ->
      JsonObject(
        mapOf(
          "terms" to
            JsonArray(GlossaryApplier.match(text, entries(input)).map { JsonPrimitive(it.term) })
        )
      )
    "prompt_lines" ->
      JsonObject(
        mapOf(
          "lines" to
            JsonArray(GlossaryApplier.promptLines(text, entries(input)).map { JsonPrimitive(it) })
        )
      )
    "offline_mask" -> {
      val r = GlossaryApplier.maskForOffline(text, entries(input))
      JsonObject(
        mapOf(
          "masked" to JsonPrimitive(r.masked),
          "terms" to
            JsonArray(
              r.terms.map {
                JsonObject(
                  mapOf(
                    "source" to JsonPrimitive(it.source),
                    "replacement" to JsonPrimitive(it.replacement),
                  )
                )
              }
            ),
        )
      )
    }
    "offline_restore" -> {
      val terms =
        input.getValue("terms").jsonArray.map {
          val o = it.jsonObject
          OfflineTerm(
            o.getValue("source").jsonPrimitive.content,
            o.getValue("replacement").jsonPrimitive.content,
          )
        }
      val translated = input.getValue("translated").jsonPrimitive.content
      JsonObject(
        mapOf("text" to JsonPrimitive(GlossaryApplier.restoreAfterOffline(translated, terms)))
      )
    }
    else -> error("unknown glossary op: $op")
  }
}
