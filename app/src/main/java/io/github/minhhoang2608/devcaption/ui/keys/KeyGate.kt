package io.github.minhhoang2608.devcaption.ui.keys

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStore

/** Shows [content] once every [required] key is saved, otherwise the step-by-step guide. */
@Composable
fun KeyGate(
  required: Set<KeyService>,
  keyStore: KeyStore,
  onOpenSettings: () -> Unit,
  content: @Composable () -> Unit,
) {
  val vm: KeyGateViewModel =
    viewModel(
      key = "key_gate_" + required.sorted().joinToString("_"),
      factory =
        remember(keyStore, required) {
          viewModelFactory { initializer { KeyGateViewModel(keyStore, required) } }
        },
    )
  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }
  when (val s = vm.state.collectAsStateWithLifecycle().value) {
    KeyGateState.Loading -> Unit
    KeyGateState.Ready -> content()
    is KeyGateState.Missing -> NoKeyGuide(s.missing, onOpenSettings)
  }
}
