package io.github.minhhoang2608.devcaption

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.minhhoang2608.devcaption.ui.nav.DevCaptionAppShell
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.translate.IncomingTextBus

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    if (savedInstanceState == null) handleIncoming(intent)
    setContent { DevCaptionTheme { DevCaptionAppShell() } }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleIncoming(intent)
  }

  private fun handleIncoming(intent: Intent?) {
    val text = intent?.getStringExtra(IncomingTextBus.EXTRA_INCOMING_TEXT) ?: return
    if (text.isBlank()) return
    val auto = intent.getBooleanExtra(IncomingTextBus.EXTRA_AUTO_TRANSLATE, false)
    (application as DevCaptionApp).container.incomingTextBus.publish(text, auto)
  }
}
