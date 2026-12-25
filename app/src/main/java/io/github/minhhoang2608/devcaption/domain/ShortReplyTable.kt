package io.github.minhhoang2608.devcaption.domain

/**
 * Built-in EN→VI answers for one- and two-word fillers and replies ("K?", "Okay", "Right?"). An LLM
 * tends to answer such a caption instead of translating it, so these never reach a model.
 */
object ShortReplyTable {
  private val table: Map<String, String> =
    mapOf(
      "k" to "Ok",
      "ok" to "Ok",
      "okay" to "Ok",
      "yeah" to "Vâng",
      "yes" to "Vâng",
      "yep" to "Vâng",
      "yup" to "Vâng",
      "right" to "Đúng",
      "sure" to "Chắc chắn rồi",
      "got it" to "Hiểu rồi",
      "thanks" to "Cảm ơn",
      "thank you" to "Cảm ơn",
      "no" to "Không",
      "nope" to "Không",
    )

  private val fillers = setOf("uh", "um", "hmm", "mhm", "uh-huh", "huh", "mm", "ah", "oh")
  private val trailing = Regex("[?!.,…]+$")
  private val spaces = Regex("\\s+")
  private val repeated = Regex("(.)\\1{2,}")

  /** The Vietnamese text for [en], or null when [en] is not a known short reply. */
  fun lookup(en: String): String? {
    val trimmed = en.trim()
    val question = trimmed.endsWith("?")
    val key =
      trimmed.lowercase().replace(trailing, "").trim().replace(repeated, "$1").replace(spaces, " ")
    if (key.isEmpty() || key.split(" ").size > 2) return null
    val base =
      table[key]
        ?: when (key) {
          "mmhm",
          "mmhmm" -> "Mhm"
          else -> null
        }
        ?: if (key in fillers) trimmed.replace(trailing, "") else null
    return base?.let {
      when {
        !question -> it
        key == "right" -> "Đúng không?"
        else -> "$it?"
      }
    }
  }
}
