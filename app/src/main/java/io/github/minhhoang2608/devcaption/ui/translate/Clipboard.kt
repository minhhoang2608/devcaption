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
