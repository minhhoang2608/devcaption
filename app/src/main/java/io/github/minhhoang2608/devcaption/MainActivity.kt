package io.github.minhhoang2608.devcaption

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.toArgb
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import io.github.minhhoang2608.devcaption.data.fake.E2eImageScenario
import io.github.minhhoang2608.devcaption.data.fake.E2eSpeechScenario
import io.github.minhhoang2608.devcaption.data.fake.E2eSummaryScenario
import io.github.minhhoang2608.devcaption.ui.nav.DevCaptionAppShell
import io.github.minhhoang2608.devcaption.ui.processtext.ProcessTextActivity
import io.github.minhhoang2608.devcaption.ui.theme.SavedModeTheme
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.isDark
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.translate.IncomingTextBus
import io.github.minhhoang2608.devcaption.ui.translate.parseIncoming
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    installSplashScreen()
    super.onCreate(savedInstanceState)
    val settings = (application as DevCaptionApp).container.settingsRepository
    val initialMode = settings.themeModeNow()
    applyColorMode(initialMode.isDark(isSystemDark()))
    if (savedInstanceState == null) prepareE2e()
    if (savedInstanceState == null) handleIncoming(intent)
    val modes = settings.settings.map { it.themeMode }
    setContent { SavedModeTheme(modes, initialMode, ::applyColorMode) { DevCaptionAppShell() } }
  }

  private fun isSystemDark() =
    resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
      Configuration.UI_MODE_NIGHT_YES

  /**
   * The parts outside Compose. Resources follow the phone, so the bar icons and the background
   * behind the first frame are set here to match the mode of the app.
   */
  private fun applyColorMode(dark: Boolean) {
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
      navigationBarStyle = SystemBarStyle.auto(LIGHT_NAV_SCRIM, DARK_NAV_SCRIM) { dark },
    )
    val colors = if (dark) darkDevCaptionColors() else lightDevCaptionColors()
    window.setBackgroundDrawable(ColorDrawable(colors.bgMid.toArgb()))
  }

  /** E2E only: short writes that must finish before the first screen reads keys and sessions. */
  private fun prepareE2e() {
    val container = (application as DevCaptionApp).container
    if (container.isE2E) {
      container.e2eSpeechScenario =
        E2eSpeechScenario.fromArg(intent.getStringExtra(E2E_SPEECH_SCENARIO))
      container.e2eImageScenario =
        E2eImageScenario.fromArg(intent.getStringExtra(E2E_IMAGE_SCENARIO))
      container.e2eSummaryScenario =
        E2eSummaryScenario.fromArg(intent.getStringExtra(E2E_SUMMARY_SCENARIO))
    }
    if (container.isE2E && intent.getStringExtra(E2E_PREFILL_KEYS) == "true") {
      runBlocking { container.prefillE2eKeys() }
    }
    if (container.isE2E && intent.getStringExtra(E2E_EMPTY_SESSIONS) == "true") {
      runBlocking { container.clearE2eSessions() }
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
    // E2E only: Maestro cannot use the text-selection menu of another app either.
    val e2eSelection = if (container.isE2E) intent.getStringExtra(E2E_PROCESS_TEXT) else null
    if (e2eSelection != null) {
      startActivity(
        Intent(this, ProcessTextActivity::class.java)
          .putExtra(Intent.EXTRA_PROCESS_TEXT, e2eSelection)
      )
      return
    }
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
    /** The defaults of enableEdgeToEdge(), for phones with three navigation buttons. */
    private val LIGHT_NAV_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
    private val DARK_NAV_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)

    const val E2E_SHARE_TEXT = "e2e_share_text"
    const val E2E_PROCESS_TEXT = "e2e_process_text"
    const val E2E_PREFILL_KEYS = "e2e_prefill_keys"
    const val E2E_EMPTY_SESSIONS = "e2e_empty_sessions"
    const val E2E_SPEECH_SCENARIO = "e2e_speech_scenario"
    const val E2E_IMAGE_SCENARIO = "e2e_image_scenario"
    const val E2E_SUMMARY_SCENARIO = "e2e_summary_scenario"
  }
}
