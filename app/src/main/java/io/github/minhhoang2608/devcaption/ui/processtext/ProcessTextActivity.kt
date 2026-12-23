package io.github.minhhoang2608.devcaption.ui.processtext

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    setContent {
      SavedModeTheme(modes, initialMode) {
        val state by vm.state.collectAsStateWithLifecycle()
        var copied by remember { mutableStateOf(false) }
        LaunchedEffect(vm) {
          vm.events.collect {
            when (it) {
              ProcessTextEvent.Copied -> copied = true
              ProcessTextEvent.OpenInApp -> openInApp()
            }
          }
        }
        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
          ProcessTextCard(state, copied, vm::onCopy, vm::onOpenInApp)
        }
      }
    }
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
}
