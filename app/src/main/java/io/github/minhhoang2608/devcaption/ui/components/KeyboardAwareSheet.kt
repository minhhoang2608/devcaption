package io.github.minhhoang2608.devcaption.ui.components

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import io.github.minhhoang2608.devcaption.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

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
 * True when an open sheet has its [targetBottomPx] under the keyboard top. The decision comes from
 * the geometry, not from a keyboard event, so a keyboard that was already open (or one that took
 * the sheet's anchor back during the show animation) is caught as well.
 */
internal fun needsResettle(
  targetBottomPx: Float,
  windowHeightPx: Int,
  imeBottomPx: Int,
  visible: Boolean,
): Boolean {
  if (!visible) return false
  if (targetBottomPx == SheetBottomTarget.UNKNOWN || imeBottomPx <= 0) return false
  return targetBottomPx > windowHeightPx - imeBottomPx + TOLERANCE_PX
}

/** True when the keyboard just went from open to closed while the sheet is open. */
internal fun shouldSettleAfterKeyboardClosed(
  previousImePx: Int,
  imePx: Int,
  open: Boolean,
): Boolean = open && previousImePx > 0 && imePx <= 0

private const val TOLERANCE_PX = 1f
private const val POLL_MS = 50L

/**
 * How many px the target still has to move up to clear the keyboard top, given where the target and
 * the keyboard are now. Zero when it is clear, the keyboard is closed or the target unknown.
 */
internal fun overlapPx(targetBottomPx: Float, windowHeightPx: Int, imeBottomPx: Int): Int {
  if (targetBottomPx == SheetBottomTarget.UNKNOWN || imeBottomPx <= 0) return 0
  val overlap = targetBottomPx - (windowHeightPx - imeBottomPx)
  return if (overlap > TOLERANCE_PX) kotlin.math.ceil(overlap).toInt() else 0
}

/**
 * How far (px, negative) the extra padding can shrink: a measurement taken before the sheet's own
 * keyboard inset was laid out may have asked for too much, and the target then floats far above the
 * keyboard. A small gap is kept.
 */
internal fun surplusPx(
  targetBottomPx: Float,
  windowHeightPx: Int,
  imeBottomPx: Int,
  extraPx: Int,
): Int {
  if (targetBottomPx == SheetBottomTarget.UNKNOWN || imeBottomPx <= 0 || extraPx <= 0) return 0
  val spare = (windowHeightPx - imeBottomPx) - targetBottomPx - KEEP_GAP_PX
  return if (spare > 0f) -minOf(extraPx, spare.toInt()) else 0
}

private const val KEEP_GAP_PX = 16f

/**
 * The bottom padding (px) the sheet content needs so the target ends above the keyboard. Padding
 * already applied moved the target up, so a new overlap is added on top of it; a closed keyboard
 * resets it.
 */
internal fun nextExtraPaddingPx(currentExtraPx: Int, overlapPx: Int, imeBottomPx: Int): Int =
  if (imeBottomPx <= 0) 0 else maxOf(0, currentExtraPx + overlapPx)

private const val TAG = "DevCaptionSheet"
private const val STUCK_GRACE_MS = 100L

/** What to do with a composed sheet whose state may disagree with what is drawn. */
internal enum class SheetFix {
  None,
  Expand,
}

/**
 * A composed sheet that is not leaving must end up `Expanded/Expanded`. When the show animation is
 * cut short (animations off, a window change) the state can stay `Hidden` while the sheet is drawn
 * expanded; the next anchor update then moves it away. After [STUCK_GRACE_MS] without settling it
 * is expanded again. A hide in progress (current `Expanded`, target `Hidden`) is a user gesture and
 * is never fought, nor is any dismissal that went through [KeyboardAwareSheet.onDismissRequest].
 */
@OptIn(ExperimentalMaterial3Api::class)
internal fun stuckSheetAction(
  current: SheetValue,
  target: SheetValue,
  dismissing: Boolean,
  stuckMs: Long,
): SheetFix {
  if (dismissing || stuckMs < STUCK_GRACE_MS) return SheetFix.None
  if (current == SheetValue.Expanded && target == SheetValue.Expanded) return SheetFix.None
  if (current == SheetValue.Expanded && target == SheetValue.Hidden) return SheetFix.None
  return SheetFix.Expand
}

/** A modal sheet state that keeps a composed sheet expanded, and knows when the user closes it. */
@OptIn(ExperimentalMaterial3Api::class)
@Stable
class KeyboardAwareSheet internal constructor(val sheetState: SheetState) {
  // Never reset on purpose: the sheet leaves composition after a dismissal, which drops this state.
  // A parent that ignores onDismiss keeps a sheet that is hidden but no longer re-expanded, which
  // is the user's choice and also what the parent asked for by not removing it.
  var dismissing by mutableStateOf(false)
    private set

  internal var onDismiss: () -> Unit = {}

  /** Pass to `ModalBottomSheet(onDismissRequest = …)`: every user dismissal goes through here. */
  val onDismissRequest: () -> Unit = {
    dismissing = true
    onDismiss()
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberKeyboardAwareSheet(onDismiss: () -> Unit): KeyboardAwareSheet {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val sheet = remember { KeyboardAwareSheet(sheetState) }
  val latest by rememberUpdatedState(onDismiss)
  sheet.onDismiss = { latest() }
  LaunchedEffect(sheet) {
    // Only the "stuck" boolean is collected: expand() itself moves `targetValue`, and a flow of
    // the raw state would cancel the very expand() it started.
    snapshotFlow {
        stuckSheetAction(
          sheetState.currentValue,
          sheetState.targetValue,
          sheet.dismissing,
          STUCK_GRACE_MS,
        ) == SheetFix.Expand
      }
      .distinctUntilChanged()
      .collectLatest { stuck ->
        if (!stuck) return@collectLatest
        // While the state stays stuck it is retried: an expand() cut short by an anchor update
        // leaves the state where it was.
        while (true) {
          delay(STUCK_GRACE_MS)
          if (sheet.dismissing) break
          try {
            sheetState.expand()
          } catch (e: CancellationException) {
            currentCoroutineContext().ensureActive()
          }
          if (sheetState.currentValue == SheetValue.Expanded) break
        }
      }
  }
  return sheet
}

/**
 * Keeps [bottomTarget] above the keyboard. The keyboard inset may never reach the sheet window (the
 * sheet is laid out as if the keyboard were closed), and then `expand()` moves nothing, so the
 * layout itself changes: the returned value is a bottom padding (px) for the sheet content that
 * lifts the target above the keyboard. The sheet also settles on its expanded anchor again. Both
 * the Compose inset and the root window inset are read each frame while the sheet is open (the root
 * inset is not snapshot state, so it is polled into state).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberKeyboardClearancePx(sheet: KeyboardAwareSheet, bottomTarget: SheetBottomTarget?): Int {
  if (bottomTarget == null) return 0
  val sheetState = sheet.sheetState
  val density = LocalDensity.current
  val ime = WindowInsets.ime
  val view = LocalView.current
  var rootIme by remember { mutableIntStateOf(0) }
  var extra by remember { mutableIntStateOf(0) }
  var lastIme by remember { mutableIntStateOf(0) }
  DisposableEffect(view) {
    fun read() {
      val now =
        ViewCompat.getRootWindowInsets(view)?.getInsets(WindowInsetsCompat.Type.ime())?.bottom ?: 0
      if (now != rootIme) rootIme = now
    }
    // A plain handler poll: unlike a frame loop it does not keep Compose "busy" for tests.
    val handler = Handler(Looper.getMainLooper())
    val poll =
      object : Runnable {
        override fun run() {
          read()
          handler.postDelayed(this, POLL_MS)
        }
      }
    handler.post(poll)
    onDispose { handler.removeCallbacks(poll) }
  }
  LaunchedEffect(sheet, density, ime, view, bottomTarget) {
    snapshotFlow {
        val imeBottom = maxOf(ime.getBottom(density), rootIme)
        val overlap = overlapPx(bottomTarget.bottomPx, view.rootView.height, imeBottom)
        val surplus = surplusPx(bottomTarget.bottomPx, view.rootView.height, imeBottom, extra)
        // The state may be stale (see stuckSheetAction), so only "composed, not leaving" counts.
        val open = !sheet.dismissing
        val settled = needsResettle(bottomTarget.bottomPx, view.rootView.height, imeBottom, open)
        listOf(
          imeBottom,
          overlap,
          if (settled) 1 else 0,
          if (open) surplus else 0,
          if (open) 1 else 0,
        )
      }
      .collect { (imeBottom, overlap, settledFlag, surplus, openFlag) ->
        val settled = settledFlag == 1
        val closed = shouldSettleAfterKeyboardClosed(lastIme, imeBottom, openFlag == 1)
        if (BuildConfig.E2E) {
          val offset = runCatching { sheetState.requireOffset() }.getOrNull()
          Log.d(
            TAG,
            "current=${sheetState.currentValue} target=${sheetState.targetValue} " +
              "offset=$offset ime=$imeBottom targetBottom=${bottomTarget.bottomPx} " +
              "settled=$settled closed=$closed",
          )
        }
        lastIme = imeBottom
        // Only a settled sheet is measured: the show animation moves the target by itself.
        val delta = if (settled) overlap else surplus
        extra = nextExtraPaddingPx(extra, delta, imeBottom)
        if (settled || closed) sheetState.expand()
      }
  }
  return extra
}

/**
 * Hides the keyboard through the window that owns [view]. A sheet is its own dialog window, so the
 * activity-level hide may not reach it: the insets controller and the input method manager of the
 * sheet's own window are asked as well.
 */
fun hideKeyboardInOwnWindow(view: View) {
  val window = (view.parent as? DialogWindowProvider)?.window
  if (window != null) {
    WindowCompat.getInsetsController(window, view).hide(WindowInsetsCompat.Type.ime())
  }
  val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
  imm?.hideSoftInputFromWindow(view.windowToken, 0)
  window?.decorView?.windowToken?.let { imm?.hideSoftInputFromWindow(it, 0) }
  window?.currentFocus?.windowToken?.let { imm?.hideSoftInputFromWindow(it, 0) }
}
