package io.github.minhhoang2608.devcaption.ui.translate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.TextEngine

@Composable
fun TranslateRoute(
  onOpenSettings: () -> Unit = {},
  onTopBarChip: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val app = LocalContext.current.applicationContext as DevCaptionApp
  val vm: TranslateViewModel = viewModel(factory = TranslateViewModel.factory(app.container))
  val state by vm.state.collectAsStateWithLifecycle()
  val snackbar = remember { SnackbarHostState() }
  val copied = stringResource(R.string.translate_copied)
  LaunchedEffect(state.chipSource) { onTopBarChip(state.chipSource.label) }
  LaunchedEffect(vm) {
    vm.events.collect { event ->
      when (event) {
        TranslateEvent.Copied -> snackbar.showSnackbar(copied)
        TranslateEvent.OpenSettings -> onOpenSettings()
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
    onTextEngineChange = vm::onTextEngineChange,
    modifier = modifier,
  )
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
  onTextEngineChange: (TextEngine) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  Scaffold(
    modifier = modifier.fillMaxSize().testTag("screen_translate"),
    snackbarHost = { SnackbarHost(snackbarHostState) },
  ) { padding ->
    Column(Modifier.padding(padding).fillMaxSize()) {
      state.error?.let { ErrorBar(it, onErrorDismiss, onOpenSettings) }
      Column(
        Modifier.weight(1f)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        LanguageRow(state.direction, onSwap)
        EngineSelector(state.effectiveEngine, state.offlineOnly, onTextEngineChange)
        InputField(state, onInputChange, onTranslate)
        ResultBox(state, onCopy, onToggleFavorite, onKeepTermsChange)
      }
      state.usage?.let { UsageBar(it, Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) }
    }
  }
}
