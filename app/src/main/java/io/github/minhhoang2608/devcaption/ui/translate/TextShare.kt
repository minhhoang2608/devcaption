package io.github.minhhoang2608.devcaption.ui.translate

import android.app.Activity
import android.content.Context
import android.content.Intent

/** Opens the Android share sheet with a translation. */
object TextShare {
  fun buildIntent(text: String): Intent =
    Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)

  fun share(context: Context, text: String) {
    val chooser = Intent.createChooser(buildIntent(text), null)
    if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(chooser)
  }
}
