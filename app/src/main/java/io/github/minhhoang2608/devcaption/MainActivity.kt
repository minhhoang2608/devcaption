package io.github.minhhoang2608.devcaption

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import io.github.minhhoang2608.devcaption.data.fake.E2eImageScenario
import io.github.minhhoang2608.devcaption.data.fake.E2eSpeechScenario
import io.github.minhhoang2608.devcaption.ui.nav.DevCaptionAppShell
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.translate.IncomingTextBus
import io.github.minhhoang2608.devcaption.ui.translate.parseIncoming
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    installSplashScreen()
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    if (savedInstanceState == null) prefillKeysForE2e()
    if (savedInstanceState == null) handleIncoming(intent)
    setContent { DevCaptionTheme { DevCaptionAppShell() } }
  }

  /** E2E only: an in-memory write that must finish before the key gate first looks. */
  private fun prefillKeysForE2e() {
    val container = (application as DevCaptionApp).container
    if (container.isE2E) {
      container.e2eSpeechScenario =
        E2eSpeechScenario.fromArg(intent.getStringExtra(E2E_SPEECH_SCENARIO))
      container.e2eImageScenario =
        E2eImageScenario.fromArg(intent.getStringExtra(E2E_IMAGE_SCENARIO))
    }
    if (container.isE2E && intent.getStringExtra(E2E_PREFILL_KEYS) == "true") {
      runBlocking { container.prefillE2eKeys() }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleIncoming(intent)
  }

  private fun handleIncoming(intent: Intent?) {
    if (intent == null) return
    val container = (application as DevCaptionApp).container
    // E2E only: Maestro cannot fire ACTION_SEND, so a launch argument stands in for one.
    val e2eShare = if (container.isE2E) intent.getStringExtra(E2E_SHARE_TEXT) else null
    val request =
      if (e2eShare != null) {
        parseIncoming(Intent.ACTION_SEND, "text/plain", e2eShare, null, false)
      } else {
        parseIncoming(
          action = intent.action,
          type = intent.type,
          extraText = intent.getCharSequenceExtra(Intent.EXTRA_TEXT),
          internalText = intent.getStringExtra(IncomingTextBus.EXTRA_INCOMING_TEXT),
          internalAuto = intent.getBooleanExtra(IncomingTextBus.EXTRA_AUTO_TRANSLATE, false),
        )
      }
    request?.let { container.incomingTextBus.publish(it.text, it.autoTranslate) }
  }

  companion object {
    const val E2E_SHARE_TEXT = "e2e_share_text"
    const val E2E_PREFILL_KEYS = "e2e_prefill_keys"
    const val E2E_SPEECH_SCENARIO = "e2e_speech_scenario"
    const val E2E_IMAGE_SCENARIO = "e2e_image_scenario"
  }
}
