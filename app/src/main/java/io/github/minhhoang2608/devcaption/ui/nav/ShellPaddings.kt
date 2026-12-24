package io.github.minhhoang2608.devcaption.ui.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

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
  fun update(chrome: ShellChrome, padding: PaddingValues, direction: LayoutDirection) {
    val copy =
      PaddingValues(
        start = padding.calculateStartPadding(direction),
        top = padding.calculateTopPadding(),
        end = padding.calculateEndPadding(direction),
        bottom = padding.calculateBottomPadding(),
      )
    if (byChrome[chrome] != copy) byChrome[chrome] = copy
    if (latest != copy) latest = copy
  }

  fun of(route: String, listening: Boolean = false): PaddingValues =
    byChrome[shellChrome(route, listening)] ?: latest
}

/**
 * A destination inside the space left by the bars that belong to [route]. That space includes the
 * system bars, so they are consumed: a screen with its own top bar must not add them again.
 */
@Composable
fun ShellPage(
  route: String,
  paddings: ShellPaddings,
  listening: Boolean = false,
  content: @Composable () -> Unit,
) {
  val padding = paddings.of(route, listening)
  val direction = LocalLayoutDirection.current
  // On a tab the page reaches the window bottom, so lists draw behind the transparent bar. The
  // bar height goes to the content as an inset instead.
  val tabBar = shellChrome(route, listening).showTabBar
  val inset = if (tabBar) padding.calculateBottomPadding() else 0.dp
  val pagePadding =
    if (tabBar)
      PaddingValues(
        start = padding.calculateStartPadding(direction),
        top = padding.calculateTopPadding(),
        end = padding.calculateEndPadding(direction),
        bottom = 0.dp,
      )
    else padding
  // The bar is transparent, so anything drawn above the page's top edge would show through it.
  // Clip the top only: the sides and bottom stay open for the navigation slide.
  Box(
    Modifier.fillMaxSize().padding(pagePadding).consumeWindowInsets(padding).drawWithContent {
      clipToTopEdge { this@drawWithContent.drawContent() }
    }
  ) {
    CompositionLocalProvider(LocalShellBottomInset provides inset) { content() }
  }
}

/**
 * The height the bottom bars (tab bar, and the "Đang nghe" bar when minimised) cover on a tab page.
 * Lists add it to their bottom `contentPadding`; it is 0 on pages without a tab bar.
 */
val LocalShellBottomInset = compositionLocalOf { 0.dp }

/** [this] plus the shell bottom inset and [extra] below the content. */
@Composable
fun PaddingValues.plusShellBottom(extra: Dp = 0.dp): PaddingValues {
  val direction = LocalLayoutDirection.current
  return PaddingValues(
    start = calculateStartPadding(direction),
    top = calculateTopPadding(),
    end = calculateEndPadding(direction),
    bottom = calculateBottomPadding() + LocalShellBottomInset.current + extra,
  )
}

/** Clips [draw] at the top edge only; the sides and bottom stay open for the navigation slide. */
internal fun DrawScope.clipToTopEdge(draw: DrawScope.() -> Unit) {
  clipRect(top = 0f, left = -size.width, right = size.width * 2, bottom = size.height * 2) {
    draw()
  }
}
