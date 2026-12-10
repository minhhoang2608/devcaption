package io.github.minhhoang2608.devcaption.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.KeyChecker
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStore
import io.github.minhhoang2608.devcaption.domain.ModelCatalog
import io.github.minhhoang2608.devcaption.domain.OfflinePackManager
import io.github.minhhoang2608.devcaption.domain.PackState
import io.github.minhhoang2608.devcaption.domain.SettingsRepository
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Services with a key field in Cài đặt. */
val SETTINGS_KEY_SERVICES = listOf(KeyService.OPENROUTER, KeyService.DEEPGRAM, KeyService.SONIOX)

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

/** Preferences and offline-pack sections of Cài đặt. */
data class PrefsState(
  val models: List<String> = emptyList(),
  val defaultModel: String = AppSettings.DEFAULT_MODEL,
  val fallbackModels: List<String> = emptyList(),
  val captionViSp: Int = AppSettings().captionSizeViSp,
  val captionEnSp: Int = AppSettings().captionSizeEnSp,
  val dailyCapInput: String = "",
  val dailyCapError: Boolean = false,
  val offlineOnly: Boolean = false,
  val speechSource: SpeechSource = SpeechSource.AUTO,
  val pack: PackState = PackState.NotDownloaded,
)

/** Callbacks of the preferences sections. */
class PrefsActions(
  val onDefaultModel: (String) -> Unit = {},
  val onMoveFallback: (Int, Boolean) -> Unit = { _, _ -> },
  val onCaptionSize: (Int) -> Unit = {},
  val onDailyCapInput: (String) -> Unit = {},
  val onOfflineOnly: (Boolean) -> Unit = {},
  val onSpeechSource: (SpeechSource) -> Unit = {},
  val onDownloadPack: () -> Unit = {},
  val onDeletePack: () -> Unit = {},
)

data class SettingsUiState(
  val keys: Map<KeyService, KeySectionState> =
    SETTINGS_KEY_SERVICES.associateWith { KeySectionState() },
  val prefs: PrefsState = PrefsState(),
)

/** Dot as thousands separator: 1000 → "1.000". */
fun formatDailyCap(cap: Int): String =
  cap.toString().reversed().chunked(3).joinToString(".").reversed()

class SettingsViewModel(
  private val keyStore: KeyStore,
  private val keyChecker: KeyChecker,
  private val settingsRepository: SettingsRepository,
  private val modelCatalog: ModelCatalog,
  private val packManager: OfflinePackManager,
  private val dispatcher: CoroutineDispatcher = Dispatchers.Main,
) : ViewModel() {
  private val _state = MutableStateFlow(SettingsUiState())
  val state: StateFlow<SettingsUiState> = _state.asStateFlow()

  private var storedFallbacks: List<String> = emptyList()
  private var cachedModels: List<String> = emptyList()

  init {
    viewModelScope.launch(dispatcher) {
      cachedModels =
        try {
          modelCatalog.freeModels()
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (e: Exception) {
          emptyList()
        }
      _state.update { it.copy(prefs = it.prefs.withModels()) }
    }
    viewModelScope.launch(dispatcher) {
      settingsRepository.settings.collect { s ->
        storedFallbacks = s.models.drop(1)
        _state.update { cur ->
          val p = cur.prefs
          val typed = p.dailyCapInput.filter { it.isDigit() }.toIntOrNull()
          cur.copy(
            prefs =
              p.copy(
                  defaultModel = s.models.first(),
                  captionViSp = s.captionSizeViSp,
                  captionEnSp = s.captionSizeEnSp,
                  dailyCapInput =
                    if (typed == s.dailyCap) p.dailyCapInput else formatDailyCap(s.dailyCap),
                  dailyCapError = if (typed == s.dailyCap) p.dailyCapError else false,
                  offlineOnly = s.offlineOnly,
                  speechSource = s.speechSource,
                )
                .withModels()
          )
        }
      }
    }
    viewModelScope.launch(dispatcher) {
      packManager.state.collect { pack ->
        _state.update { it.copy(prefs = it.prefs.copy(pack = pack)) }
      }
    }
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

  /** Models shown as default choices (stored default included even if the list is empty). */
  private fun PrefsState.withModels(): PrefsState {
    val choices = (cachedModels + defaultModel).distinct()
    val ordered = (storedFallbacks + cachedModels).distinct().filter { it != defaultModel }
    return copy(models = choices, fallbackModels = ordered)
  }

  fun onDefaultModel(id: String) {
    viewModelScope.launch(dispatcher) {
      settingsRepository.setModels(
        listOf(id) + settingsRepository.settings.first().models.filter { it != id }
      )
    }
  }

  /** Moves the fallback at [index] one place up or down; out-of-range moves do nothing. */
  fun onMoveFallback(index: Int, up: Boolean) {
    val list = _state.value.prefs.fallbackModels.toMutableList()
    val target = if (up) index - 1 else index + 1
    if (index !in list.indices || target !in list.indices) return
    java.util.Collections.swap(list, index, target)
    viewModelScope.launch(dispatcher) {
      val first = settingsRepository.settings.first().models.first()
      settingsRepository.setModels(listOf(first) + list)
    }
  }

  fun onCaptionSize(sp: Int) {
    viewModelScope.launch(dispatcher) {
      settingsRepository.setCaptionSizeViSp(sp.coerceIn(AppSettings.CAPTION_SIZE_RANGE))
    }
  }

  fun onDailyCapInput(text: String) {
    val digits = text.filter { it.isDigit() }
    val cap = digits.toIntOrNull() ?: 0
    val invalid = cap < 1
    _state.update {
      it.copy(prefs = it.prefs.copy(dailyCapInput = digits, dailyCapError = invalid))
    }
    if (!invalid) viewModelScope.launch(dispatcher) { settingsRepository.setDailyCap(cap) }
  }

  fun onOfflineOnly(value: Boolean) {
    viewModelScope.launch(dispatcher) { settingsRepository.setOfflineOnly(value) }
  }

  fun onSpeechSource(source: SpeechSource) {
    viewModelScope.launch(dispatcher) { settingsRepository.setSpeechSource(source) }
  }

  fun onDownloadPack() {
    viewModelScope.launch(dispatcher) { packManager.download() }
  }

  fun onDeletePack() {
    viewModelScope.launch(dispatcher) { packManager.delete() }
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
        SettingsViewModel(
          app.container.keyStore,
          app.container.keyChecker,
          app.container.settingsRepository,
          app.container.modelCatalog,
          app.container.offlinePackManager,
        )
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
