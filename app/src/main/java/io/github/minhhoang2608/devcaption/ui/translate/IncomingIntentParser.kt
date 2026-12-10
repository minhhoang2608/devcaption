package io.github.minhhoang2608.devcaption.ui.translate

import android.content.Intent

/** What the Dịch screen should receive from an intent. */
data class IncomingRequest(val text: String, val autoTranslate: Boolean)

/**
 * Pure mapping from intent fields to an [IncomingRequest]. `ACTION_SEND` + `text/plain` is the
 * share target; the internal extras come from the selection menu / floating window. The text is
 * never trimmed so code and URLs survive byte for byte.
 */
fun parseIncoming(
  action: String?,
  type: String?,
  extraText: CharSequence?,
  internalText: String?,
  internalAuto: Boolean,
): IncomingRequest? {
  if (action == Intent.ACTION_SEND && type == "text/plain") {
    val text = extraText?.toString()
    return if (text.isNullOrBlank()) null else IncomingRequest(text, autoTranslate = true)
  }
  if (internalText.isNullOrBlank()) return null
  return IncomingRequest(internalText, internalAuto)
}
