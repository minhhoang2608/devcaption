package io.github.minhhoang2608.devcaption.ui.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

/**
 * The space the shell bars take, per [ShellChrome]. The bars change as soon as the route changes,
 * while the old screen is still fading out. If that screen got the new, larger area, its list would
 * scroll to fill it and come back at the wrong place. So each screen uses the space of its own
 * bars.
 */
class ShellPaddings {
  private val byChrome = mutableStateMapOf<ShellChrome, PaddingValues>()
  private var latest by mutableStateOf(PaddingValues())

  /** [padding] can be backed by state that changes with the bars, so its values are copied. */
  fun update(chrome: ShellChrome, padding: PaddingValues) {
    val copy =
      PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding())
    if (byChrome[chrome] != copy) byChrome[chrome] = copy
    if (latest != copy) latest = copy
  }

  fun of(route: String, listening: Boolean = false): PaddingValues =
    byChrome[shellChrome(route, listening)] ?: latest
}

/** A destination inside the space left by the bars that belong to [route]. */
@Composable
fun ShellPage(
  route: String,
  paddings: ShellPaddings,
  listening: Boolean = false,
  content: @Composable () -> Unit,
) {
  Box(Modifier.fillMaxSize().padding(paddings.of(route, listening))) { content() }
}
