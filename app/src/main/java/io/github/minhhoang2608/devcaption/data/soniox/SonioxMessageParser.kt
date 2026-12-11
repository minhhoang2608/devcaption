package io.github.minhhoang2608.devcaption.data.soniox

import io.github.minhhoang2608.devcaption.domain.SpeechEvent
import io.github.minhhoang2608.devcaption.domain.SpeechFailureKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Maps Soniox speaker labels ("1", "2", …) to stable 0-based indices in order of first use. */
class SpeakerIndexMap {
  private val indices = LinkedHashMap<String, Int>()

  fun indexOf(label: String?): Int {
    if (label.isNullOrEmpty()) return 0
    return indices.getOrPut(label) { indices.size }
  }
}

/** What one Soniox message means: events to show, an error, and/or the end of the stream. */
data class SonioxOutput(
  val events: List<SpeechEvent> = emptyList(),
  val failure: SpeechEvent.Failed? = null,
  val finished: Boolean = false,
)

/**
 * Stateful per stream. Final tokens are appended to a pending sentence; non-final tokens replace
 * the previous interim. A sentence ends at `.`, `?`, `!`, an `<end>` token, a speaker change or
 * when the stream finishes.
 */
class SonioxTranscriptAssembler {
  private data class Tok(val text: String, val speaker: Int, val labelled: Boolean)

  private val speakers = SpeakerIndexMap()
  private val pending = ArrayList<Tok>()
  private var lastInterim: SpeechEvent.Interim? = null

  fun accept(message: String): SonioxOutput {
    val root =
      try {
        Json.parseToJsonElement(message).jsonObject
      } catch (_: Exception) {
        return SonioxOutput()
      }
    failureOf(root)?.let {
      return SonioxOutput(failure = it)
    }
    val events = ArrayList<SpeechEvent>()
    val nonFinal = StringBuilder()
    var nonFinalSpeaker: Int? = null
    for (el in root["tokens"]?.let { runCatching { it.jsonArray }.getOrNull() }.orEmpty()) {
      val tok = el as? JsonObject ?: continue
      val text = tok["text"]?.jsonPrimitive?.contentOrNull ?: continue
      val isFinal = tok["is_final"]?.jsonPrimitive?.booleanOrNull ?: false
      val label = tok["speaker"]?.jsonPrimitive?.contentOrNull
      if (!isFinal) {
        if (text != END_TOKEN) {
          nonFinal.append(text)
          if (!label.isNullOrEmpty()) nonFinalSpeaker = speakers.indexOf(label)
        }
        continue
      }
      if (text == END_TOKEN) {
        flush(events)
        continue
      }
      val speaker = speakers.indexOf(label)
      if (pending.isNotEmpty() && pending.last().speaker != speaker) flush(events)
      pending.add(Tok(text, speaker, !label.isNullOrEmpty()))
      if (text.trimEnd().lastOrNull() in SENTENCE_END) flush(events)
    }
    val finished = root["finished"]?.jsonPrimitive?.booleanOrNull ?: false
    if (finished) {
      flush(events)
    } else {
      val text = (pending.joinToString("") { it.text } + nonFinal).trim()
      // The newest labelled token says who is talking now.
      val speaker = nonFinalSpeaker ?: pending.lastOrNull { it.labelled }?.speaker
      val interim = SpeechEvent.Interim(text, speaker)
      if (text.isNotEmpty() && interim != lastInterim) {
        lastInterim = interim
        events.add(interim)
      }
    }
    return SonioxOutput(events = events, finished = finished)
  }

  private fun flush(out: MutableList<SpeechEvent>) {
    val text = pending.joinToString("") { it.text }.trim()
    if (text.isNotEmpty()) {
      val counts = LinkedHashMap<Int, Int>()
      var best = pending.first().speaker
      var bestCount = 0
      for (t in pending) {
        val c = (counts[t.speaker] ?: 0) + 1
        counts[t.speaker] = c
        if (c > bestCount) {
          bestCount = c
          best = t.speaker
        }
      }
      out.add(SpeechEvent.Final(text, best))
    }
    pending.clear()
    lastInterim = null
  }

  private fun failureOf(root: JsonObject): SpeechEvent.Failed? {
    val code = root["error_code"]?.jsonPrimitive?.intOrNull
    val type = root["error_type"]?.jsonPrimitive?.contentOrNull
    if (code == null && type == null) return null
    return SpeechEvent.Failed(failureReason(code, type), failureKind(code, type))
  }

  private companion object {
    const val END_TOKEN = "<end>"
    val SENTENCE_END = setOf('.', '?', '!')
  }
}

/** Branches on the error code and type only, never on the message text. */
internal fun failureKind(code: Int?, type: String?): SpeechFailureKind =
  when {
    code == 401 || code == 403 || type == "unauthenticated" || type == "permission_denied" ->
      SpeechFailureKind.AuthRejected
    code == 402 ||
      type?.endsWith("_balance_exhausted") == true ||
      type?.endsWith("_budget_exhausted") == true -> SpeechFailureKind.QuotaExhausted
    else -> SpeechFailureKind.Network
  }

private fun failureReason(code: Int?, type: String?): String =
  "Soniox error" + (code?.let { " $it" } ?: "") + (type?.let { " ($it)" } ?: "")
