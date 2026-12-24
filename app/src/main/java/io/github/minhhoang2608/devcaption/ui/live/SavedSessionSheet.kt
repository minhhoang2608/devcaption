package io.github.minhhoang2608.devcaption.ui.live

import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import io.github.minhhoang2608.devcaption.domain.SessionSummaryState
import io.github.minhhoang2608.devcaption.domain.SummaryStatus
import io.github.minhhoang2608.devcaption.ui.components.SheetBottomTarget
import io.github.minhhoang2608.devcaption.ui.components.hideKeyboardInOwnWindow
import io.github.minhhoang2608.devcaption.ui.components.rememberKeyboardClearancePx
import io.github.minhhoang2608.devcaption.ui.components.sheetBottomTarget
import io.github.minhhoang2608.devcaption.ui.history.SessionFormat
import io.github.minhhoang2608.devcaption.ui.history.messageRes
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.PillShape
import io.github.minhhoang2608.devcaption.ui.theme.cssGradientLine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** "Đã lưu phiên" after stopping (mockup LiveStopped). The session is already stored. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SavedSessionSheet(
  session: SessionSummary,
  onRename: (Long, String) -> Unit,
  onContinue: (Long) -> Unit,
  onOpen: (Long) -> Unit,
  onDismiss: () -> Unit,
  summary: SessionSummaryState? = null,
) {
  var name by rememberSaveable(session.id) { mutableStateOf("") }
  val rename by rememberUpdatedState(onRename)
  val saveName = { if (name.isNotBlank()) rename(session.id, name) }
  // Covers every way out of the sheet, and leaving the app while it is open.
  LifecycleResumeEffect(session.id) { onPauseOrDispose { saveName() } }
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val bottomTarget = remember { SheetBottomTarget() }
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    modifier = Modifier.statusBarsPadding(),
    // Half open, the sheet would hide its buttons.
    sheetState = sheetState,
    dragHandle = null,
    contentWindowInsets = { WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom) },
  ) {
    val clearancePx = rememberKeyboardClearancePx(sheetState, bottomTarget)
    SavedSessionContent(
      session,
      name,
      onNameChange = { name = it },
      onNameDone = saveName,
      onContinue = { onContinue(session.id) },
      onOpen = { onOpen(session.id) },
      modifier = Modifier.padding(bottom = with(LocalDensity.current) { clearancePx.toDp() }),
      // Only the name field must clear the keyboard; the buttons stay reachable by scrolling.
      nameFieldModifier = Modifier.sheetBottomTarget(bottomTarget),
      summary = summary,
    )
  }
}

@Composable
internal fun SavedSessionContent(
  session: SessionSummary,
  name: String,
  onNameChange: (String) -> Unit,
  onNameDone: () -> Unit,
  onContinue: () -> Unit,
  onOpen: () -> Unit,
  modifier: Modifier = Modifier,
  nameFieldModifier: Modifier = Modifier,
  summary: SessionSummaryState? = null,
) {
  val scheme = MaterialTheme.colorScheme
  // A focus target that is not a text field: after Done the focus lands here, so a focus restore of
  // the sheet's window cannot bring the keyboard back.
  val idleFocus = remember { FocusRequester() }
  Column(
    modifier
      .fillMaxWidth()
      .focusRequester(idleFocus)
      .focusable()
      // The sheet is its own window: the shell's resource-id export does not reach it.
      .semantics { testTagsAsResourceId = true }
      .testTag("live_saved_sheet")
      .verticalScroll(rememberScrollState())
      .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text(
      stringResource(R.string.live_saved_title),
      style = MaterialTheme.typography.titleLarge,
      color = scheme.onSurface,
      modifier = Modifier.semantics { heading() },
    )
    Text(
      listOf(
          session.title,
          SessionFormat.durationText(session.durationSec),
          stringResource(R.string.live_saved_speakers, session.speakerCount),
        )
        .joinToString(" · "),
      style = MaterialTheme.typography.bodyMedium,
      color = scheme.onSurfaceVariant,
      modifier = Modifier.testTag("live_saved_info"),
    )
    if (summary != null && summary.status != SummaryStatus.NONE) SummaryBlock(summary)
    NameField(name, session.title, onNameChange, onNameDone, idleFocus, nameFieldModifier)
    SheetButtons(onContinue, onOpen)
  }
}

/**
 * The current name is the hint, as in the mockup: typing gives a new name, an empty field keeps it.
 */
/** Seam for tests: hides the keyboard through the window that owns the given view. */
internal val LocalOwnWindowKeyboardHider =
  staticCompositionLocalOf<(View) -> Unit> { ::hideKeyboardInOwnWindow }

private const val REHIDE_FRAMES = 5
private const val REHIDE_STEP_MS = 100L

@Composable
private fun NameField(
  value: String,
  currentName: String,
  onValueChange: (String) -> Unit,
  onDone: () -> Unit,
  idleFocus: FocusRequester,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  var fieldFocused by remember { mutableStateOf(false) }
  val keyboard = LocalSoftwareKeyboardController.current
  val bringIntoView = remember { BringIntoViewRequester() }
  val scope = rememberCoroutineScope()
  val textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp)
  val focus = LocalFocusManager.current
  val view = LocalView.current
  val hideOwnWindowKeyboard = LocalOwnWindowKeyboardHider.current
  BasicTextField(
    value = value,
    onValueChange = onValueChange,
    singleLine = true,
    textStyle = textStyle.copy(color = scheme.onSurface),
    cursorBrush = SolidColor(scheme.primary),
    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
    keyboardActions =
      KeyboardActions(
        onDone = {
          onDone()
          val moved = runCatching { idleFocus.requestFocus() }.getOrDefault(false)
          if (!moved) focus.clearFocus(force = true)
          keyboard?.hide()
          hideOwnWindowKeyboard(view)
          // Safety net: hide again for a few frames unless the user taps the field again.
          scope.launch {
            repeat(REHIDE_FRAMES) {
              delay(REHIDE_STEP_MS)
              if (fieldFocused) return@launch
              hideOwnWindowKeyboard(view)
            }
          }
        }
      ),
    // The label belongs to the field: TalkBack reads both and a tap on it gives focus.
    modifier =
      modifier
        .fillMaxWidth()
        .bringIntoViewRequester(bringIntoView)
        .onFocusChanged {
          fieldFocused = it.isFocused
          if (it.isFocused) scope.launch { bringIntoView.bringIntoView() }
        }
        .testTag("live_saved_name")
        .semantics(mergeDescendants = true) {},
    decorationBox = { field ->
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          stringResource(R.string.live_saved_name),
          style = MaterialTheme.typography.labelLarge,
          color = scheme.onSurface,
        )
        Box(
          Modifier.fillMaxWidth()
            .heightIn(min = 52.dp)
            .border(1.5.dp, scheme.outline, MaterialTheme.shapes.small)
            .padding(horizontal = 16.dp, vertical = 8.dp),
          contentAlignment = Alignment.CenterStart,
        ) {
          if (value.isEmpty()) {
            Text(currentName, style = textStyle, color = scheme.onSurfaceVariant)
          }
          field()
        }
      }
    },
  )
}

@Composable
private fun SheetButtons(onContinue: () -> Unit, onOpen: () -> Unit) {
  if (largeFont()) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      ContinueButton(onContinue, Modifier.fillMaxWidth())
      OpenButton(onOpen, Modifier.fillMaxWidth())
    }
  } else {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      ContinueButton(onContinue, Modifier.weight(1f))
      OpenButton(onOpen, Modifier.weight(1f))
    }
  }
}

@Composable
private fun ContinueButton(onClick: () -> Unit, modifier: Modifier) {
  val scheme = MaterialTheme.colorScheme
  Button(
    onClick = onClick,
    modifier = modifier.heightIn(min = 48.dp).testTag("live_saved_continue"),
    shape = PillShape,
    colors =
      ButtonDefaults.buttonColors(
        containerColor = scheme.primaryContainer,
        contentColor = scheme.onPrimaryContainer,
      ),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
  ) {
    Icon(
      painterResource(R.drawable.ic_tab_live),
      contentDescription = null,
      modifier = Modifier.size(20.dp),
    )
    Spacer(Modifier.width(8.dp))
    Text(stringResource(R.string.live_continue), style = MaterialTheme.typography.labelLarge)
  }
}

@Composable
private fun OpenButton(onClick: () -> Unit, modifier: Modifier) {
  val colors = LocalDevCaptionColors.current
  Button(
    onClick = onClick,
    modifier =
      modifier.heightIn(min = 48.dp).testTag("live_saved_open").clip(PillShape).drawBehind {
        val (start, end) = cssGradientLine(100f, size)
        drawRect(Brush.linearGradient(listOf(colors.gradStart, colors.gradEnd), start, end))
      },
    shape = PillShape,
    colors =
      ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = colors.onGrad),
    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
  ) {
    Text(
      stringResource(R.string.live_saved_open),
      style = MaterialTheme.typography.labelLarge,
      fontSize = 15.sp,
      fontWeight = FontWeight.Bold,
    )
  }
}

/**
 * The summary in the sheet: its own scroll box with a bounded height keeps the buttons on screen.
 */
@Composable
private fun SummaryBlock(summary: SessionSummaryState) {
  val scheme = MaterialTheme.colorScheme
  Column(
    Modifier.fillMaxWidth().testTag("live_saved_summary"),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text(
      stringResource(R.string.summary_title),
      style = MaterialTheme.typography.labelLarge,
      color = scheme.onSurface,
    )
    when (summary.status) {
      SummaryStatus.PENDING ->
        Row(
          Modifier.testTag("live_saved_summary_pending"),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
          Text(
            stringResource(R.string.summary_pending),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
          )
        }
      SummaryStatus.FAILED ->
        Text(
          stringResource(summary.errorReason.messageRes()),
          style = MaterialTheme.typography.bodyMedium,
          color = scheme.onSurfaceVariant,
          modifier = Modifier.testTag("live_saved_summary_failed"),
        )
      else -> Unit
    }
    val text = summary.text
    if (!text.isNullOrBlank() && summary.status != SummaryStatus.NONE) {
      val dim = summary.status != SummaryStatus.READY
      Box(
        Modifier.fillMaxWidth()
          .heightIn(max = 180.dp)
          .clip(MaterialTheme.shapes.small)
          .background(scheme.surfaceVariant.copy(alpha = 0.5f))
          .verticalScroll(rememberScrollState())
          .padding(12.dp)
          .testTag("live_saved_summary_text")
      ) {
        Text(
          text,
          style = MaterialTheme.typography.bodyMedium,
          color = if (dim) scheme.onSurfaceVariant else scheme.onSurface,
        )
      }
    }
  }
}
