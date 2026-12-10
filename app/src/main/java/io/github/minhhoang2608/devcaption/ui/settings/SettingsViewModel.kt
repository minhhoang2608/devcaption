package io.github.minhhoang2608.devcaption.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.KeyChecker
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Services with a key field in Cài đặt. Soniox is added by its own ticket. */
val SETTINGS_KEY_SERVICES = listOf(KeyService.OPENROUTER, KeyService.DEEPGRAM)

sealed interface CheckUi {
  data object Valid : CheckUi

  data object Invalid : CheckUi

  data object NoNetwork : CheckUi

  data class Other(val code: Int?, val message: String) : CheckUi
}

data class KeySectionState(
  val input: String = "",
  val masked: String? = null,
  val checking: Boolean = false,
  val result: CheckUi? = null,
) {
  /** Never prints the text the user is typing. */
  override fun toString(): String =
    "KeySectionState(input=<${input.length} chars>, masked=$masked, checking=$checking, " +
      "result=$result)"
}

data class SettingsUiState(
  val keys: Map<KeyService, KeySectionState> =
    SETTINGS_KEY_SERVICES.associateWith { KeySectionState() }
)

class SettingsViewModel(
  private val keyStore: KeyStore,
  private val keyChecker: KeyChecker,
  private val dispatcher: CoroutineDispatcher = Dispatchers.Main,
) : ViewModel() {
  private val _state = MutableStateFlow(SettingsUiState())
  val state: StateFlow<SettingsUiState> = _state.asStateFlow()

  init {
    viewModelScope.launch(dispatcher) {
      SETTINGS_KEY_SERVICES.forEach { service ->
        val masked = keyStore.masked(service)
        update(service) { it.copy(masked = masked) }
      }
    }
  }

  fun onInputChange(service: KeyService, text: String) = update(service) { it.copy(input = text) }

  fun onSave(service: KeyService) {
    val key = _state.value.keys[service]?.input?.trim().orEmpty()
    if (key.isEmpty()) return
    // Drop the typed key from state right away; only the local copy goes to the store.
    update(service) { it.copy(input = "") }
    viewModelScope.launch(dispatcher) {
      keyStore.save(service, key)
      val masked = keyStore.masked(service)
      update(service) { it.copy(masked = masked, result = null) }
    }
  }

  fun onCheck(service: KeyService) {
    val section = _state.value.keys[service] ?: return
    if (section.masked == null || section.checking) return
    update(service) { it.copy(checking = true, result = null) }
    viewModelScope.launch(dispatcher) {
      val result =
        try {
          keyChecker.check(service).toUi()
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (e: Exception) {
          CheckUi.Other(null, e.javaClass.simpleName)
        }
      update(service) { it.copy(checking = false, result = result) }
    }
  }

  private fun update(service: KeyService, block: (KeySectionState) -> KeySectionState) {
    _state.update { s ->
      val current = s.keys[service] ?: return@update s
      s.copy(keys = s.keys + (service to block(current)))
    }
  }

  companion object {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
      initializer {
        val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as DevCaptionApp
        SettingsViewModel(app.container.keyStore, app.container.keyChecker)
      }
    }
  }
}

private fun KeyCheckResult.toUi(): CheckUi =
  when (this) {
    KeyCheckResult.Valid -> CheckUi.Valid
    KeyCheckResult.Invalid -> CheckUi.Invalid
    KeyCheckResult.NoNetwork -> CheckUi.NoNetwork
    is KeyCheckResult.Other -> CheckUi.Other(code, message)
  }
