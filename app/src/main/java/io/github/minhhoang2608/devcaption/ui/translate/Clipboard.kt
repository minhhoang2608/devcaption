package io.github.minhhoang2608.devcaption.ui.translate

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

fun interface Clipboard {
  fun setText(text: String)
}

/** Never logs the text. */
class AndroidClipboard(private val context: Context) : Clipboard {
  override fun setText(text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    manager.setPrimaryClip(ClipData.newPlainText("DevCaption", text))
  }
}

/** The text on the clipboard, or null when it is empty or holds something else. Never logs it. */
internal fun readClipboardText(context: Context): String? {
  val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
  val clip = manager.primaryClip ?: return null
  return if (clip.itemCount == 0) null else clip.getItemAt(0).text?.toString()
}
