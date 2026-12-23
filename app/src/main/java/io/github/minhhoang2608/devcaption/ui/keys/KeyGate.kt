package io.github.minhhoang2608.devcaption.ui.keys

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.AppContainer
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStore
import io.github.minhhoang2608.devcaption.domain.translatesOffline

/**
 * Shows [content] once every [required] key is saved, otherwise asks for the missing key right
 * here. OpenRouter is not asked for while text translation works offline, see [translatesOffline].
 */
@Composable
fun KeyGate(
  required: Set<KeyService>,
  keyStore: KeyStore,
  container: AppContainer = (LocalContext.current.applicationContext as DevCaptionApp).container,
  anyOf: List<KeyService> = emptyList(),
  content: @Composable () -> Unit,
) {
  val vm: KeyGateViewModel =
    viewModel(
      key = "key_gate_" + required.sorted().joinToString("_") + "_any_" + anyOf.joinToString("_"),
      factory =
        remember(keyStore, required, anyOf, container) {
          viewModelFactory {
            initializer {
              KeyGateViewModel(
                keyStore,
                required,
                container.keyChecker,
                container.keyCheckHistory,
                translatesOffline(container.settingsRepository, container.offlinePackManager),
                anyOf,
              )
            }
          }
        },
    )
  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }
  when (val s = vm.state.collectAsStateWithLifecycle().value) {
    KeyGateState.Loading -> Unit
    KeyGateState.Ready -> content()
    is KeyGateState.NeedsKey -> {
      val service = s.serviceToAskFor()
      KeyEntryScreen(
        service,
        vm.input,
        onInputChange = { vm.input = it },
        onSave = { vm.saveAndCheck(service, vm.input) },
        saving = s is KeyGateState.Saving,
        error =
          (s as? KeyGateState.Error)?.message?.let {
            stringResource(it.res, *it.args.toTypedArray())
          },
      )
    }
  }
}

private fun KeyGateState.NeedsKey.serviceToAskFor(): KeyService =
  when (this) {
    is KeyGateState.Missing -> missing.first()
    is KeyGateState.Saving -> service
    is KeyGateState.Error -> service
  }
