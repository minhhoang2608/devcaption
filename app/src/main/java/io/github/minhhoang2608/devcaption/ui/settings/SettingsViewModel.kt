package io.github.minhhoang2608.devcaption.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.domain.AddResult
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.KeyChecker
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStore
import io.github.minhhoang2608.devcaption.domain.ModelAvailability
import io.github.minhhoang2608.devcaption.domain.ModelCatalog
import io.github.minhhoang2608.devcaption.domain.ModelListManager
import io.github.minhhoang2608.devcaption.domain.OfflinePackManager
import io.github.minhhoang2608.devcaption.domain.PackState
import io.github.minhhoang2608.devcaption.domain.SettingsRepository
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import io.github.minhhoang2608.devcaption.domain.VisionAiConsent
import io.github.minhhoang2608.devcaption.ui.translate.Clipboard
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

enum class ModelAddError {
  NotFound,
  Unverified,
}

/** Preferences and offline-pack sections of Cài đặt. */
data class PrefsState(
  /** Saved models in try order; the first one is the main model. */
  val selectedModels: List<String> = emptyList(),
  /** `:free` models from OpenRouter that are not selected yet. */
  val catalogModels: List<String> = emptyList(),
  val unavailable: Set<String> = emptySet(),
  val modelIdInput: String = "",
  val modelAddError: ModelAddError? = null,
  val captionViSp: Int = AppSettings().captionSizeViSp,
  val captionEnSp: Int = AppSettings().captionSizeEnSp,
  val dailyCapInput: String = "",
  val dailyCapError: Boolean = false,
  val offlineOnly: Boolean = false,
  val showLatency: Boolean = false,
  /** Lines copied by the last tap on "Sao chép log thời gian dịch"; null before any tap. */
  val latencyCopiedLines: Int? = null,
  val speechSource: SpeechSource = SpeechSource.AUTO,
  val pack: PackState = PackState.NotDownloaded,
  /** True only when the user allowed sending images to an AI model. */
  val visionAi: Boolean = false,
  val visionModel: String = AppSettings().visionModel,
  val visionBackupModel: String? = null,
  /** Free vision models from the catalog that are not selected yet. */
  val visionCatalog: List<String> = emptyList(),
)

/** Callbacks of the preferences sections. */
class PrefsActions(
  val onModelIdInput: (String) -> Unit = {},
  val onAddTypedModel: () -> Unit = {},
  val onAddCatalogModel: (String) -> Unit = {},
  val onMoveModel: (String, Boolean) -> Unit = { _, _ -> },
  val onRemoveModel: (String) -> Unit = {},
  val onCaptionSize: (Int) -> Unit = {},
  val onDailyCapInput: (String) -> Unit = {},
  val onOfflineOnly: (Boolean) -> Unit = {},
  val onShowLatency: (Boolean) -> Unit = {},
  val onCopyLatencyLog: () -> Unit = {},
  val onSpeechSource: (SpeechSource) -> Unit = {},
  val onDownloadPack: () -> Unit = {},
  val onDeletePack: () -> Unit = {},
  val onVisionAi: (Boolean) -> Unit = {},
  val onVisionMoveUp: () -> Unit = {},
  val onVisionRemoveBackup: () -> Unit = {},
  val onVisionAddCatalog: (String) -> Unit = {},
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
  private val modelListManager: ModelListManager,
  private val modelAvailability: ModelAvailability,
  private val packManager: OfflinePackManager,
  private val dispatcher: CoroutineDispatcher = Dispatchers.Main,
  /** The newest live translation timing lines, oldest first. */
  private val latencyLines: () -> List<String> = { emptyList() },
  private val clipboard: Clipboard = Clipboard {},
) : ViewModel() {
  private val _state = MutableStateFlow(SettingsUiState())
  val state: StateFlow<SettingsUiState> = _state.asStateFlow()

  private var cachedModels: List<String> = emptyList()
  private var cachedVisionModels: List<String> = emptyList()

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
      cachedVisionModels =
        try {
          modelCatalog.freeVisionModels()
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (e: Exception) {
          emptyList()
        }
      _state.update { it.copy(prefs = it.prefs.withCatalog()) }
    }
    viewModelScope.launch(dispatcher) {
      try {
        modelListManager.refreshAvailability()
      } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
      } catch (e: Exception) {
        // Offline or failing lookup: keep the stored availability marks.
      }
    }
    viewModelScope.launch(dispatcher) {
      modelAvailability.unavailable.collect { set ->
        _state.update { it.copy(prefs = it.prefs.copy(unavailable = set)) }
      }
    }
    viewModelScope.launch(dispatcher) {
      settingsRepository.settings.collect { s ->
        _state.update { cur ->
          val p = cur.prefs
          val typed = p.dailyCapInput.filter { it.isDigit() }.toIntOrNull()
          cur.copy(
            prefs =
              p.copy(
                  selectedModels = s.models,
                  captionViSp = s.captionSizeViSp,
                  captionEnSp = s.captionSizeEnSp,
                  dailyCapInput =
                    if (typed == s.dailyCap) p.dailyCapInput else formatDailyCap(s.dailyCap),
                  dailyCapError = if (typed == s.dailyCap) p.dailyCapError else false,
                  offlineOnly = s.offlineOnly,
                  showLatency = s.showLatency,
                  speechSource = s.speechSource,
                  visionAi = s.visionAiConsent == VisionAiConsent.ALLOWED,
                  visionModel = s.visionModel,
                  visionBackupModel = s.visionBackupModel,
                )
                .withCatalog()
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

  /** Free catalog models that are not selected yet. */
  private fun PrefsState.withCatalog(): PrefsState =
    copy(
      catalogModels = cachedModels.filter { it !in selectedModels },
      visionCatalog =
        cachedVisionModels.filter { it != visionModel && it != visionBackupModel },
    )

  fun onModelIdInput(text: String) {
    _state.update { it.copy(prefs = it.prefs.copy(modelIdInput = text, modelAddError = null)) }
  }

  fun onAddTypedModel() {
    val id = _state.value.prefs.modelIdInput.trim()
    if (id.isEmpty()) return
    addModel(id, typed = true)
  }

  fun onAddCatalogModel(id: String) = addModel(id, typed = false)

  private fun addModel(id: String, typed: Boolean) {
    viewModelScope.launch(dispatcher) {
      val result =
        try {
          modelListManager.add(id)
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (e: Exception) {
          AddResult.Unverified
        }
      _state.update { cur ->
        val p = cur.prefs
        val next =
          when (result) {
            AddResult.Added ->
              p.copy(modelAddError = null, modelIdInput = if (typed) "" else p.modelIdInput)
            AddResult.NotFound -> p.copy(modelAddError = ModelAddError.NotFound)
            AddResult.Unverified -> p.copy(modelAddError = ModelAddError.Unverified)
          }
        cur.copy(prefs = next)
      }
    }
  }

  fun onMoveModel(id: String, up: Boolean) {
    viewModelScope.launch(dispatcher) { settingsRepository.moveModel(id, up) }
  }

  fun onRemoveModel(id: String) {
    viewModelScope.launch(dispatcher) { settingsRepository.removeModel(id) }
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

  fun onShowLatency(value: Boolean) {
    viewModelScope.launch(dispatcher) { settingsRepository.setShowLatency(value) }
  }

  /** Copies the recent timing lines, one per line; with none it copies nothing. */
  fun onCopyLatencyLog() {
    val lines = latencyLines()
    if (lines.isNotEmpty()) clipboard.setText(lines.joinToString("\n"))
    _state.update { it.copy(prefs = it.prefs.copy(latencyCopiedLines = lines.size)) }
  }

  fun onSpeechSource(source: SpeechSource) {
    viewModelScope.launch(dispatcher) { settingsRepository.setSpeechSource(source) }
  }

  fun onVisionAi(on: Boolean) {
    viewModelScope.launch(dispatcher) {
      settingsRepository.setVisionAiConsent(
        if (on) VisionAiConsent.ALLOWED else VisionAiConsent.DENIED
      )
    }
  }

  /** The backup becomes the main vision model (the two swap). */
  fun onVisionMoveUp() {
    val backup = _state.value.prefs.visionBackupModel ?: return
    viewModelScope.launch(dispatcher) { settingsRepository.setVisionModel(backup) }
  }

  fun onVisionRemoveBackup() {
    viewModelScope.launch(dispatcher) { settingsRepository.setVisionBackupModel(null) }
  }

  /** Fills or replaces the backup; the main model is never replaced from the catalog. */
  fun onVisionAddCatalog(id: String) {
    viewModelScope.launch(dispatcher) { settingsRepository.setVisionBackupModel(id) }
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
          app.container.modelListManager,
          app.container.modelAvailability,
          app.container.offlinePackManager,
          latencyLines = app.container.latencyLog::lines,
          clipboard = app.container.clipboard,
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
