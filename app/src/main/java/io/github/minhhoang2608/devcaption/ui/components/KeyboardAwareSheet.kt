package io.github.minhhoang2608.devcaption.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/** The window bottom (px) of the element that must stay above the keyboard, e.g. "Lưu". */
@Stable
class SheetBottomTarget {
  var bottomPx by mutableFloatStateOf(UNKNOWN)
    internal set

  fun reset() {
    bottomPx = UNKNOWN
  }

  companion object {
    const val UNKNOWN = -1f
  }
}

/** Marks the element whose bottom edge must end above the keyboard. */
fun Modifier.sheetBottomTarget(target: SheetBottomTarget): Modifier = onGloballyPositioned {
  target.bottomPx = it.boundsInWindow().bottom
}

/**
 * True when an open, settled sheet has its [targetBottomPx] under the keyboard top. The decision
 * comes from the geometry, not from a keyboard event, so a keyboard that was already open (or one
 * that took the sheet's anchor back during the show animation) is caught as well.
 */
@OptIn(ExperimentalMaterial3Api::class)
internal fun needsResettle(
  targetBottomPx: Float,
  windowHeightPx: Int,
  imeBottomPx: Int,
  target: SheetValue,
  current: SheetValue,
  visible: Boolean,
): Boolean {
  if (!visible || target != SheetValue.Expanded || current != SheetValue.Expanded) return false
  if (targetBottomPx == SheetBottomTarget.UNKNOWN || imeBottomPx <= 0) return false
  return targetBottomPx > windowHeightPx - imeBottomPx + TOLERANCE_PX
}

private const val TOLERANCE_PX = 1f

/**
 * Keeps [bottomTarget] above the keyboard: when it ends below the keyboard top, the sheet settles
 * on its expanded anchor again. A cancelled `expand()` is retried on the next change.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResettleAboveKeyboard(sheetState: SheetState, bottomTarget: SheetBottomTarget?) {
  if (bottomTarget == null) return
  val density = LocalDensity.current
  val ime = WindowInsets.ime
  val view = LocalView.current
  LaunchedEffect(sheetState, density, ime, view, bottomTarget) {
    snapshotFlow {
        val composeIme = ime.getBottom(density)
        val rootIme =
          ViewCompat.getRootWindowInsets(view)?.getInsets(WindowInsetsCompat.Type.ime())?.bottom
            ?: 0
        // The dialog window may not receive the Compose inset: the root insets are the fallback.
        val imeBottom = maxOf(composeIme, rootIme)
        needsResettle(
          bottomTarget.bottomPx,
          view.rootView.height,
          imeBottom,
          sheetState.targetValue,
          sheetState.currentValue,
          sheetState.isVisible,
        )
      }
      .collect { needs -> if (needs) sheetState.expand() }
  }
}
