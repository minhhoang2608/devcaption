package io.github.minhhoang2608.devcaption.ui.processtext

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.MainActivity
import io.github.minhhoang2608.devcaption.ui.theme.SavedModeTheme
import kotlinx.coroutines.flow.map

/**
 * Entry of the "DevCaption" item in the text-selection menu. It never returns a result, so the
 * source app's text is never replaced, whether the selection is read-only or editable.
 */
class ProcessTextActivity : ComponentActivity() {
  private val vm: ProcessTextViewModel by viewModels {
    ProcessTextViewModel.factory((application as DevCaptionApp).container)
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val text = intent?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString().orEmpty()
    if (text.isBlank()) {
      finish()
      return
    }
    vm.start(text)
    val settings = (application as DevCaptionApp).container.settingsRepository
    val initialMode = settings.themeModeNow()
    val modes = settings.settings.map { it.themeMode }
    val maxHeight =
      (resources.configuration.screenHeightDp * MAX_SCREEN_FRACTION)
        .dp
        .coerceAtLeast(MinPanelHeight)
    setContent {
      SavedModeTheme(modes, initialMode) {
        val state by vm.state.collectAsStateWithLifecycle()
        LaunchedEffect(vm) {
          vm.events.collect {
            when (it) {
              ProcessTextEvent.OpenInApp -> openInApp()
            }
          }
        }
        ProcessTextCard(
          state,
          vm::onCopy,
          vm::onOpenInApp,
          onClose = ::finish,
          // This window is not under the shell, so it exports the test tags itself.
          modifier =
            Modifier.semantics { testTagsAsResourceId = true }
              .heightIn(max = maxHeight)
              .padding(12.dp),
        )
      }
    }
    // After setContent: creating the decor of a dialog window resets its size.
    window.setLayout(
      WindowManager.LayoutParams.MATCH_PARENT,
      WindowManager.LayoutParams.WRAP_CONTENT,
    )
    window.setGravity(Gravity.BOTTOM)
  }

  private fun openInApp() {
    // No incoming extras: the bus already holds the text and the preset result.
    startActivity(
      Intent(this, MainActivity::class.java)
        .addFlags(
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_SINGLE_TOP
        )
    )
    finish()
  }

  private companion object {
    /** Keeps the top half free, with the navigation bar below the panel. */
    const val MAX_SCREEN_FRACTION = 0.44f

    /** In landscape the translation still needs a few lines. */
    val MinPanelHeight = 240.dp
  }
}
