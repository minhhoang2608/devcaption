package io.github.minhhoang2608.devcaption.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.minhhoang2608.devcaption.domain.ThemeMode
import kotlinx.coroutines.flow.Flow

/** Whether the app is dark in this mode on a phone that is dark or not ([systemDark]). */
fun ThemeMode.isDark(systemDark: Boolean): Boolean =
  when (this) {
    ThemeMode.AUTO -> systemDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
  }

/**
 * [DevCaptionTheme] in the mode picked in Cài đặt. A new value of [modes] recolours [content] in
 * place, so its state is kept. [initial] is the stored mode, read before the first frame.
 */
@Composable
fun SavedModeTheme(
  modes: Flow<ThemeMode>,
  initial: ThemeMode,
  onDarkChange: (Boolean) -> Unit = {},
  content: @Composable () -> Unit,
) {
  val mode by modes.collectAsStateWithLifecycle(initial)
  val dark = mode.isDark(isSystemInDarkTheme())
  // Runs with the frame that shows the new colours, not one frame later.
  DisposableEffect(dark) {
    onDarkChange(dark)
    onDispose {}
  }
  DevCaptionTheme(darkTheme = dark, content = content)
}
