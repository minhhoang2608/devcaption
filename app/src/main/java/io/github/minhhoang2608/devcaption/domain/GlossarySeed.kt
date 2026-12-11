package io.github.minhhoang2608.devcaption.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/** A built-in entry and the seed version that added it (entries without `since` are version 1). */
data class SeedItem(val entry: GlossaryEntry, val since: Int)

/** Parser of the built-in glossary shipped in `assets/glossary-seed.json`. */
object GlossarySeed {
  /** @throws IllegalArgumentException when the JSON is not an array or an entry has no term. */
  fun parse(json: String): List<GlossaryEntry> = parseVersioned(json).map { it.entry }

  /**
   * Like [parse], also reading the optional `since` version of each entry.
   *
   * @throws IllegalArgumentException when `since` is not a whole number of at least 1.
   */
  fun parseVersioned(json: String): List<SeedItem> {
    val array =
      Json.parseToJsonElement(json) as? JsonArray
        ?: throw IllegalArgumentException("Glossary seed must be a JSON array")
    return array.mapIndexed { i, element ->
      val obj =
        element as? JsonObject ?: throw IllegalArgumentException("Seed entry #$i is not an object")
      val term = text(obj, "term")?.trim()
      require(!term.isNullOrBlank()) { "Seed entry #$i has a missing or blank term" }
      val sinceElement = obj["since"]
      val since =
        if (sinceElement == null || sinceElement is JsonNull) 1
        else (sinceElement as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
      require(since != null && since >= 1) { "Seed entry #$i has an invalid since version" }
      SeedItem(
        GlossaryEntry(
          term = term,
          translation = text(obj, "translation")?.trim().orEmpty(),
          keepEnglish = (obj["keepEnglish"] as? JsonPrimitive)?.booleanOrNull ?: false,
          note = text(obj, "note")?.takeIf { it.isNotBlank() },
        ),
        since,
      )
    }
  }

  private fun text(obj: JsonObject, key: String): String? {
    val v = obj[key]
    return if (v == null || v is JsonNull) null else (v as? JsonPrimitive)?.contentOrNull
  }
}
