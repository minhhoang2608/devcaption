package io.github.minhhoang2608.devcaption.ui.image

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.image.ImageRef
import io.github.minhhoang2608.devcaption.ui.translate.ActionPill
import io.github.minhhoang2608.devcaption.ui.translate.ErrorBar
import io.github.minhhoang2608.devcaption.ui.translate.UsageBar

@Composable
fun ImageRoute(
  uri: String,
  onClose: () -> Unit,
  onPickAnother: () -> Unit,
  onOpenSettings: () -> Unit = {},
  onTopBar: (ImageTopBar?) -> Unit = {},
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
  val showBar by rememberUpdatedState(onTopBar)
  val bar = state.topBar(vm::onSwap)
  DisposableEffect(bar) {
    showBar(bar)
    onDispose { showBar(null) }
  }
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
    onViewChange = vm::onViewChange,
    onPieceTap = vm::onPieceTap,
    onPieceClose = vm::onPieceClose,
    onPieceCopy = vm::onPieceCopy,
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
  onCopy: () -> Unit,
  onPickAnother: () -> Unit,
  onErrorDismiss: () -> Unit = {},
  onOpenSettings: () -> Unit = {},
  onConsent: (Boolean) -> Unit = {},
  onViewChange: (ImageView) -> Unit = {},
  onPieceTap: (Int) -> Unit = {},
  onPieceClose: () -> Unit = {},
  onPieceCopy: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  if (state.showConsentDialog) ImageConsentDialog(onConsent = onConsent, onCancel = onCancel)
  if (state.step == ImageStep.Done) {
    state.selectedBlock?.let { ImagePieceSheet(it, onPieceCopy, onPieceClose) }
  }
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
          .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement =
          Arrangement.spacedBy(
            12.dp,
            if (state.step == ImageStep.NoText) Alignment.CenterVertically else Alignment.Top,
          ),
      ) {
        when (state.step) {
          ImageStep.Reading,
          ImageStep.Layouting,
          ImageStep.Translating -> ImageProcessingCard(state, onCancel)
          ImageStep.Done ->
            state.result?.let {
              ImageResult(state, it, onViewChange, onPieceTap, onCopy, onPickAnother)
            }
          ImageStep.NoText -> ImageNoText(onPickAnother)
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
      state.usage?.let { UsageBar(it, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
    }
  }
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
