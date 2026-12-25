package io.github.minhhoang2608.devcaption.ui.translate

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.ui.nav.LocalShellBottomInset
import kotlinx.coroutines.flow.Flow

@Composable
fun TranslateRoute(
  onOpenSettings: () -> Unit = {},
  onTopBarChip: (String) -> Unit = {},
  onOpenImage: (String) -> Unit = {},
  pickImageRequested: Boolean = false,
  onPickImageConsumed: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val app = context.applicationContext as DevCaptionApp
  val vm: TranslateViewModel = viewModel(factory = TranslateViewModel.factory(app.container))
  val state by vm.state.collectAsStateWithLifecycle()
  val snackbar = remember { SnackbarHostState() }
  val clipboardEmpty = stringResource(R.string.translate_clipboard_empty)
  val container = app.container
  // The camera Uri must survive process death while the camera app is open.
  val handler =
    rememberSaveable(saver = ImageLaunchHandler.saver(container::deleteTempImage)) {
      ImageLaunchHandler(deleteTemp = container::deleteTempImage)
    }
  val openImage by rememberUpdatedState(onOpenImage)
  fun finish(result: ImageLaunch) {
    if (result is ImageLaunch.Open) openImage(result.uri)
  }
  val capture =
    rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) {
      finish(handler.onCaptureResult(it))
    }
  val picker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
      finish(handler.onPickResult(it?.toString()))
    }
  val fixture = container.e2eImageFixtureUri
  val pickImage: () -> Unit = {
    if (fixture != null) openImage(fixture)
    else picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
  }
  val takePhoto: () -> Unit = {
    if (fixture != null) openImage(fixture)
    else {
      val temp = container.tempImageStore.create()
      handler.onCaptureStarted(temp.uri.toString())
      capture.launch(temp.uri)
    }
  }
  LaunchedEffect(pickImageRequested) {
    if (pickImageRequested) {
      onPickImageConsumed()
      pickImage()
    }
  }
  val chipLabel = chipLabel(state)
  LaunchedEffect(chipLabel) { onTopBarChip(chipLabel) }
  LaunchedEffect(vm) {
    vm.events.collect { event ->
      when (event) {
        // The "Sao chép" button itself says so.
        TranslateEvent.Copied -> Unit
        TranslateEvent.OpenSettings -> onOpenSettings()
        TranslateEvent.ClipboardEmpty -> snackbar.showSnackbar(clipboardEmpty)
      }
    }
  }
  TranslateScreen(
    state = state,
    snackbarHostState = snackbar,
    onInputChange = vm::onInputChange,
    onTranslate = vm::onTranslate,
    onSwap = vm::onSwap,
    onCopy = vm::onCopy,
    onErrorDismiss = vm::onErrorDismiss,
    onOpenSettings = vm::onOpenSettings,
    onKeepTermsChange = vm::onKeepTermsChange,
    onToggleFavorite = vm::onToggleFavorite,
    onTakePhoto = takePhoto,
    onPickImage = pickImage,
    onClear = vm::onClear,
    onPaste = { vm.pasteFromClipboard(readClipboardText(context)) },
    onShare = { state.shareText?.let { TextShare.share(context, it) } },
    onOpenRecent = vm::openRecent,
    modifier = modifier,
  )
}

@Composable
private fun chipLabel(state: TranslateUiState): String =
  stringResource(
    when (state.chipSource) {
      TranslationSource.OPENROUTER -> R.string.translate_engine_openrouter
      TranslationSource.MLKIT -> R.string.translate_engine_mlkit_short
    }
  )

/**
 * The engine sheet of the source chip. It lives outside the key gate so the chip still works while
 * the key entry covers Dịch (picking OpenRouter without a key, then switching back to ML Kit).
 */
@Composable
fun TranslateEngineSheetHost(engineSheetRequests: Flow<Unit>, onChipLabel: (String) -> Unit) {
  val app = LocalContext.current.applicationContext as DevCaptionApp
  val vm: TranslateViewModel = viewModel(factory = TranslateViewModel.factory(app.container))
  val state by vm.state.collectAsStateWithLifecycle()
  val label = chipLabel(state)
  LaunchedEffect(label) { onChipLabel(label) }
  var open by rememberSaveable { mutableStateOf(false) }
  LaunchedEffect(engineSheetRequests) {
    engineSheetRequests.collect {
      vm.onEngineSheetOpened()
      open = true
    }
  }
  if (open) {
    EngineSheet(
      state.effectiveEngine,
      state.offlineOnly,
      state.usageRemaining,
      onPick = vm::onTextEngineChange,
      onDismiss = { open = false },
    )
  }
}

@Composable
fun TranslateScreen(
  state: TranslateUiState,
  snackbarHostState: SnackbarHostState,
  onInputChange: (String) -> Unit,
  onTranslate: () -> Unit,
  onSwap: () -> Unit,
  onCopy: () -> Unit,
  onErrorDismiss: () -> Unit,
  onOpenSettings: () -> Unit,
  onKeepTermsChange: (Boolean) -> Unit,
  onToggleFavorite: () -> Unit = {},
  onTakePhoto: () -> Unit = {},
  onPickImage: () -> Unit = {},
  onClear: () -> Unit = {},
  onPaste: () -> Unit = {},
  onShare: () -> Unit = {},
  onOpenRecent: (Long) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val inset = LocalShellBottomInset.current
  Scaffold(
    modifier = modifier.fillMaxSize().testTag("screen_translate"),
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets(0),
    snackbarHost = {
      SnackbarHost(
        snackbarHostState,
        Modifier.padding(bottom = inset).testTag("translate_snackbar"),
      )
    },
  ) { padding ->
    var usageHeight by remember { mutableIntStateOf(0) }
    Box(Modifier.padding(padding).fillMaxSize()) {
      Column(Modifier.fillMaxSize()) {
        state.bar?.let { ErrorBar(it, onErrorDismiss, onOpenSettings) }
        Column(
          Modifier.weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .testTag("translate_scroll")
            .padding(
              start = 16.dp,
              top = 8.dp,
              end = 16.dp,
              bottom = 16.dp + inset + with(LocalDensity.current) { usageHeight.toDp() },
            ),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          TranslateInputCard(
            state,
            onInputChange,
            onTranslate,
            onSwap,
            onClear,
            onPaste,
            onTakePhoto,
            onPickImage,
          )
          if (state.loading) LoadingCard()
          else if (state.result.isNotEmpty()) {
            ResultCard(state, onCopy, onToggleFavorite, onShare)
            KeepTermsRow(state.keepTerms, onKeepTermsChange)
          }
          if (state.showRecent) RecentTranslations(state.recent, onOpenRecent)
        }
      }
      if (state.usage == null) usageHeight = 0
      state.usage?.let {
        UsageBar(
          it,
          Modifier.align(Alignment.BottomCenter)
            .padding(start = 22.dp, end = 22.dp, bottom = 10.dp + inset)
            .onSizeChanged { size -> usageHeight = size.height },
          state.usageProgress,
        )
      }
    }
  }
}
