package io.github.minhhoang2608.devcaption.ui.image

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.ProtectedSegments
import io.github.minhhoang2608.devcaption.domain.image.BlockType
import io.github.minhhoang2608.devcaption.domain.image.ImageBlock
import io.github.minhhoang2608.devcaption.domain.image.ImageRef
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslation
import io.github.minhhoang2608.devcaption.domain.image.LayoutKind
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.translate.ActionPill
import io.github.minhhoang2608.devcaption.ui.translate.ErrorBar
import io.github.minhhoang2608.devcaption.ui.translate.LanguageRow
import io.github.minhhoang2608.devcaption.ui.translate.UsageBar
import io.github.minhhoang2608.devcaption.ui.translate.withInlineCode

@Composable
fun ImageRoute(
  uri: String,
  onClose: () -> Unit,
  onPickAnother: () -> Unit,
  onOpenSettings: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val app = LocalContext.current.applicationContext as DevCaptionApp
  val ref = remember(uri) { ImageRef(uri) }
  val vm: ImageViewModel =
    viewModel(key = "image:$uri", factory = ImageViewModel.factory(app.container, ref))
  val state by vm.state.collectAsStateWithLifecycle()
  val snackbar = remember { SnackbarHostState() }
  val copied = stringResource(R.string.translate_copied)
  val close by rememberUpdatedState(onClose)
  val pick by rememberUpdatedState(onPickAnother)
  LaunchedEffect(vm) {
    vm.events.collect { event ->
      when (event) {
        ImageEvent.Copied -> snackbar.showSnackbar(copied)
        ImageEvent.PickAnother -> pick()
        ImageEvent.Close -> close()
      }
    }
  }
  ImageScreen(
    state = state,
    snackbarHostState = snackbar,
    onCancel = vm::onCancel,
    onConsent = vm::onConsent,
    onSwap = vm::onSwap,
    onViewChange = vm::onViewChange,
    onPieceTap = vm::onPieceTap,
    onCopy = vm::onCopy,
    onPickAnother = vm::onPickAnother,
    onErrorDismiss = vm::onErrorDismiss,
    onOpenSettings = onOpenSettings,
    modifier = modifier,
  )
}

@Composable
fun ImageScreen(
  state: ImageUiState,
  snackbarHostState: SnackbarHostState,
  onCancel: () -> Unit,
  onSwap: () -> Unit,
  onCopy: () -> Unit,
  onPickAnother: () -> Unit,
  onErrorDismiss: () -> Unit = {},
  onOpenSettings: () -> Unit = {},
  onConsent: (Boolean) -> Unit = {},
  onViewChange: (ImageView) -> Unit = {},
  onPieceTap: (Int) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  if (state.showConsentDialog) ImageConsentDialog(onConsent = onConsent, onCancel = onCancel)
  Scaffold(
    modifier = modifier.fillMaxSize().testTag("screen_image"),
    containerColor = Color.Transparent,
    snackbarHost = { SnackbarHost(snackbarHostState) },
  ) { padding ->
    Column(Modifier.padding(padding).fillMaxSize()) {
      if (state.step == ImageStep.Failed) {
        state.error?.let { ErrorBar(it, onErrorDismiss, onOpenSettings) }
      }
      Column(
        Modifier.weight(1f)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        when (state.step) {
          ImageStep.Reading -> Progress(R.string.image_reading, onCancel)
          ImageStep.Layouting -> Progress(R.string.image_layouting, onCancel)
          ImageStep.Translating -> Progress(R.string.image_translating, onCancel)
          ImageStep.Done ->
            state.result?.let {
              Result(state, it, onSwap, onViewChange, onPieceTap, onCopy, onPickAnother)
            }
          ImageStep.NoText -> Message(R.string.image_no_text, "image_no_text", onPickAnother)
          ImageStep.OpenFailed ->
            Message(R.string.image_open_failed, "image_open_failed", onPickAnother)
          ImageStep.Failed ->
            ActionPill(
              stringResource(R.string.image_pick_other),
              "image_pick_other",
              Modifier.clickable(role = Role.Button, onClick = onPickAnother),
            )
        }
      }
      state.usage?.let { UsageBar(it, Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) }
    }
  }
}

@Composable
private fun Progress(text: Int, onCancel: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().testTag("image_progress"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
    Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
  }
  ActionPill(
    stringResource(R.string.image_cancel),
    "image_cancel",
    Modifier.clickable(role = Role.Button, onClick = onCancel),
  )
}

@Composable
private fun Message(text: Int, tag: String, onPickAnother: () -> Unit) {
  Text(
    stringResource(text),
    style = MaterialTheme.typography.bodyMedium,
    modifier = Modifier.testTag(tag),
  )
  Button(onClick = onPickAnother, modifier = Modifier.testTag("image_pick_other")) {
    Text(stringResource(R.string.image_pick_other))
  }
}

@Composable
private fun Result(
  state: ImageUiState,
  result: ImageTranslation,
  onSwap: () -> Unit,
  onViewChange: (ImageView) -> Unit,
  onPieceTap: (Int) -> Unit,
  onCopy: () -> Unit,
  onPickAnother: () -> Unit,
) {
  Text(
    result.source.label,
    style = MaterialTheme.typography.labelMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.testTag("image_source"),
  )
  ViewToggle(state.view, onViewChange)
  LanguageRow(state.direction, onSwap)
  if (state.view == ImageView.Overlay) {
    val overlay = state.overlay
    if (overlay == null) {
      CircularProgressIndicator(
        Modifier.size(20.dp).testTag("image_overlay_progress"),
        strokeWidth = 2.dp,
      )
    } else {
      ImageOverlayView(overlay, state.selectedPiece, onPieceTap)
    }
  } else if (result.layoutKind == LayoutKind.SIMPLE) {
    Text(
      stringResource(R.string.image_simple_layout),
      style = MaterialTheme.typography.labelMedium,
      modifier =
        Modifier.fillMaxWidth()
          .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
          .padding(horizontal = 10.dp, vertical = 6.dp)
          .testTag("image_layout_label"),
    )
    SimpleLayoutBlocks(result.blocks)
  } else {
    LayoutBlocks(result.blocks)
  }
  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    ActionPill(
      stringResource(R.string.translate_copy),
      "image_copy",
      Modifier.clickable(role = Role.Button, onClick = onCopy),
    )
    ActionPill(
      stringResource(R.string.image_other),
      "image_other",
      Modifier.clickable(role = Role.Button, onClick = onPickAnother),
    )
  }
}

/** Two adjacent buttons; the selected one is on primary-container. */
@Composable
private fun ViewToggle(view: ImageView, onViewChange: (ImageView) -> Unit) {
  val scheme = MaterialTheme.colorScheme
  Row(
    Modifier.clip(RoundedCornerShape(99.dp)).border(1.dp, scheme.outline, RoundedCornerShape(99.dp))
  ) {
    ToggleButton(R.string.image_view_layout, "image_view_layout", view == ImageView.Layout) {
      onViewChange(ImageView.Layout)
    }
    ToggleButton(R.string.image_view_overlay, "image_view_overlay", view == ImageView.Overlay) {
      onViewChange(ImageView.Overlay)
    }
  }
}

@Composable
private fun ToggleButton(label: Int, tag: String, selected: Boolean, onClick: () -> Unit) {
  val scheme = MaterialTheme.colorScheme
  Box(
    Modifier.height(48.dp)
      .background(if (selected) scheme.primaryContainer else Color.Transparent)
      .selectable(selected = selected, role = Role.Button, onClick = onClick)
      .padding(horizontal = 16.dp)
      .testTag(tag),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      stringResource(label),
      color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
      fontSize = 13.sp,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
    )
  }
}

/** The simple layout: chat messages become bubbles, every other block stays a plain block. */
@Composable
internal fun SimpleLayoutBlocks(blocks: List<ImageBlock>) {
  val speakers = senderColors(blocks)
  groupForDisplay(blocks).forEach { item ->
    when (item) {
      is DisplayItem.Run -> MessageRun(item, speakers)
      is DisplayItem.Table -> TableBlock(item)
      is DisplayItem.Single -> BlockView(item.block, item.start)
    }
  }
}

@Composable
private fun BlockView(block: ImageBlock, index: Int) {
  val colors = LocalDevCaptionColors.current
  val text = block.translation ?: block.text
  if (block.type == BlockType.CODE) {
    Text(
      text,
      fontFamily = FontFamily.Monospace,
      fontSize = 12.sp,
      softWrap = false,
      modifier =
        Modifier.fillMaxWidth()
          .background(colors.codeBg, RoundedCornerShape(8.dp))
          .horizontalScroll(rememberScrollState())
          .padding(10.dp)
          .testTag("image_block_$index"),
    )
  } else {
    val code = remember(text) { ProtectedSegments.protectedRanges(text) }
    Text(
      withInlineCode(text, colors, code, MaterialTheme.colorScheme.onSurface),
      style = MaterialTheme.typography.bodyMedium,
      modifier = Modifier.fillMaxWidth().testTag("image_block_$index"),
    )
  }
}
