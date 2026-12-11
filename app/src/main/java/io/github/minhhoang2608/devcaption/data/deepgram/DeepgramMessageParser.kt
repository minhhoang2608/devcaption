package io.github.minhhoang2608.devcaption.data.deepgram

import io.github.minhhoang2608.devcaption.domain.SpeechEvent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Turns one Deepgram text message into a [SpeechEvent]; null for anything we don't show. */
object DeepgramMessageParser {
  fun parse(text: String): SpeechEvent? =
    try {
      val root = Json.parseToJsonElement(text).jsonObject
      when (root["type"]?.jsonPrimitive?.contentOrNull) {
        "Results" -> parseResults(root)
        "UtteranceEnd" -> SpeechEvent.UtteranceEnd
        else -> null
      }
    } catch (_: Exception) {
      null
    }

  private fun parseResults(root: JsonObject): SpeechEvent? {
    val alt =
      root["channel"]?.jsonObject?.get("alternatives")?.jsonArray?.firstOrNull()?.jsonObject
        ?: return null
    val transcript = alt["transcript"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
    if (transcript.isEmpty()) return null
    val isFinal = root["is_final"]?.jsonPrimitive?.booleanOrNull ?: false
    val words = alt["words"] as? JsonArray
    return if (isFinal) SpeechEvent.Final(transcript, majoritySpeaker(words))
    else SpeechEvent.Interim(transcript, if (hasSpeaker(words)) majoritySpeaker(words) else null)
  }

  private fun hasSpeaker(words: JsonArray?): Boolean =
    words.orEmpty().any { (it as? JsonObject)?.get("speaker")?.jsonPrimitive?.intOrNull != null }

  /** Speaker with the most words; a tie goes to the first speaker that reached the max count. */
  private fun majoritySpeaker(words: JsonArray?): Int {
    val counts = LinkedHashMap<Int, Int>()
    var best = 0
    var bestCount = 0
    for (w in words.orEmpty()) {
      val speaker = (w as? JsonObject)?.get("speaker")?.jsonPrimitive?.intOrNull ?: 0
      val c = (counts[speaker] ?: 0) + 1
      counts[speaker] = c
      if (c > bestCount) {
        bestCount = c
        best = speaker
      }
    }
    return best
  }

  private fun JsonArray?.orEmpty(): List<kotlinx.serialization.json.JsonElement> =
    this ?: emptyList()
}
