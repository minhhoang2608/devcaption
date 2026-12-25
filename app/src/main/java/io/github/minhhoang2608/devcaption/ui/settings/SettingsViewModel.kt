package io.github.minhhoang2608.devcaption.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.domain.AddResult
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.KeyCheckHistory
import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.KeyChecker
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStatus
import io.github.minhhoang2608.devcaption.domain.KeyStore
import io.github.minhhoang2608.devcaption.domain.ModelAvailability
import io.github.minhhoang2608.devcaption.domain.ModelCatalog
import io.github.minhhoang2608.devcaption.domain.ModelListKind
import io.github.minhhoang2608.devcaption.domain.ModelListManager
import io.github.minhhoang2608.devcaption.domain.OfflinePackManager
import io.github.minhhoang2608.devcaption.domain.PackState
import io.github.minhhoang2608.devcaption.domain.SettingsRepository
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import io.github.minhhoang2608.devcaption.domain.ThemeMode
import io.github.minhhoang2608.devcaption.domain.VisionAiConsent
import io.github.minhhoang2608.devcaption.domain.cleanKey
import io.github.minhhoang2608.devcaption.domain.keyStatus
import io.github.minhhoang2608.devcaption.ui.translate.Clipboard
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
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
  /** Label of the last check, from storage; null until it is loaded. */
  val status: KeyStatus? = null,
) {
  /** Never prints the text the user is typing. */
  override fun toString(): String =
    "KeySectionState(input=<${input.length} chars>, masked=$masked, checking=$checking, " +
      "result=$result, status=$status)"
}

enum class ModelAddError {
  NotFound,
  Unverified,
  AlreadyInList,
  ListFull,
}

/** Preferences and offline-pack sections of Cài đặt. */
data class PrefsState(
  val themeMode: ThemeMode = ThemeMode.AUTO,
  /** Saved models in try order; the first one is the main model. */
  val selectedModels: List<String> = emptyList(),
  /** `:free` models from OpenRouter that are not selected yet. */
  val catalogModels: List<String> = emptyList(),
  val unavailable: Set<String> = emptySet(),
  /** "Thêm model" is open; [modelIdInput] and [modelAddError] belong to it. */
  val modelSheetOpen: Boolean = false,
  val modelIdInput: String = "",
  val modelAddError: ModelAddError? = null,
  val captionViSp: Int = AppSettings().captionSizeViSp,
  val captionEnSp: Int = AppSettings().captionSizeEnSp,
  /** The stored cap; [dailyCapInput] is what the field shows while the user types. */
  val dailyCap: Int = AppSettings().dailyCap,
  val dailyCapInput: String = "",
  val dailyCapError: Boolean = false,
  val offlineOnly: Boolean = false,
  val perMinuteLimit: Boolean = true,
  val showLatency: Boolean = false,
  /** Lines copied by the last tap on "Sao chép log thời gian dịch"; null before any tap. */
  val latencyCopiedLines: Int? = null,
  val speechSource: SpeechSource = SpeechSource.AUTO,
  val pack: PackState = PackState.NotDownloaded,
  /** True only when the user allowed sending images to an AI model. */
  val visionAi: Boolean = false,
  val visionModels: List<String> = AppSettings().visionModels,
  /** Free vision models from the catalog that are not selected yet. */
  val visionCatalog: List<String> = emptyList(),
) {
  /** The saved models of [kind] in try order. */
  fun models(kind: ModelListKind): List<String> =
    when (kind) {
      ModelListKind.TRANSLATE -> selectedModels
      ModelListKind.VISION -> visionModels
    }

  /** The free models that can be added to [kind]. */
  fun catalog(kind: ModelListKind): List<String> =
    when (kind) {
      ModelListKind.TRANSLATE -> catalogModels
      ModelListKind.VISION -> visionCatalog
    }
}

/** Callbacks of the preferences sections. */
class PrefsActions(
  val onThemeMode: (ThemeMode) -> Unit = {},
  val onModelIdInput: (String) -> Unit = {},
  /** Opens (true) or closes "Thêm model". */
  val onModelSheet: (Boolean) -> Unit = {},
  val onAddTypedModel: (ModelListKind) -> Unit = {},
  val onAddCatalogModel: (String, ModelListKind) -> Unit = { _, _ -> },
  val onMoveModel: (String, Boolean, ModelListKind) -> Unit = { _, _, _ -> },
  val onRemoveModel: (String, ModelListKind) -> Unit = { _, _ -> },
  val onCaptionSize: (Int) -> Unit = {},
  val onDailyCapInput: (String) -> Unit = {},
  val onOfflineOnly: (Boolean) -> Unit = {},
  val onPerMinuteLimit: (Boolean) -> Unit = {},
  val onShowLatency: (Boolean) -> Unit = {},
  val onCopyLatencyLog: () -> Unit = {},
  val onSpeechSource: (SpeechSource) -> Unit = {},
  val onDownloadPack: () -> Unit = {},
  val onDeletePack: () -> Unit = {},
  val onVisionAi: (Boolean) -> Unit = {},
)

data class SettingsUiState(
  val keys: Map<KeyService, KeySectionState> =
    SETTINGS_KEY_SERVICES.associateWith { KeySectionState() },
  val prefs: PrefsState = PrefsState(),
  /** LLM calls of the current UTC day; null until they are read. */
  val callsToday: Int? = null,
  /** "DevCaption 1.0.0-rc.7 (8)", from the installed build. */
  val versionLine: String = "",
)

sealed interface SettingsEvent {
  data object VersionCopied : SettingsEvent
}

/** Dot as thousands separator: 1000 → "1.000". */
fun formatDailyCap(cap: Int): String =
  cap.toString().reversed().chunked(3).joinToString(".").reversed()

class SettingsViewModel(
  private val keyStore: KeyStore,
  private val keyChecker: KeyChecker,
  private val keyCheckHistory: KeyCheckHistory,
  private val settingsRepository: SettingsRepository,
  private val modelCatalog: ModelCatalog,
  private val modelListManager: ModelListManager,
  private val modelAvailability: ModelAvailability,
  private val packManager: OfflinePackManager,
  /** Outlives the ViewModel so a pack download or delete is not cancelled with [viewModelScope]. */
  private val packScope: CoroutineScope,
  private val dispatcher: CoroutineDispatcher = Dispatchers.Main,
  /** The newest live translation timing lines, oldest first. */
  private val latencyLines: () -> List<String> = { emptyList() },
  private val clipboard: Clipboard = Clipboard {},
  private val readCallsToday: suspend () -> Int? = { null },
  private val versionLine: String = "",
) : ViewModel() {
  private val _state = MutableStateFlow(SettingsUiState(versionLine = versionLine))
  val state: StateFlow<SettingsUiState> = _state.asStateFlow()

  private val _events = Channel<SettingsEvent>(Channel.BUFFERED)
  val events = _events.receiveAsFlow()

  private var cachedModels: List<String> = emptyList()
  private var cachedVisionModels: List<String> = emptyList()

  /** Counts the saves of each key, so a slow check of a replaced key is dropped. */
  private val keyGenerations = mutableMapOf<KeyService, Int>()

  /** Reads local storage only: opening Cài đặt must not need the network. */
  init {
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
                  themeMode = s.themeMode,
                  selectedModels = s.models,
                  captionViSp = s.captionSizeViSp,
                  captionEnSp = s.captionSizeEnSp,
                  dailyCap = s.dailyCap,
                  dailyCapInput =
                    if (typed == s.dailyCap) p.dailyCapInput else formatDailyCap(s.dailyCap),
                  dailyCapError = if (typed == s.dailyCap) p.dailyCapError else false,
                  offlineOnly = s.offlineOnly,
                  perMinuteLimit = s.perMinuteLimit,
                  showLatency = s.showLatency,
                  speechSource = s.speechSource,
                  visionAi = s.visionAiConsent == VisionAiConsent.ALLOWED,
                  visionModels = s.visionModels,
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
        val status = status(service, masked)
        update(service) { it.copy(masked = masked, status = status) }
      }
      keyCheckHistory.accepted.collect { accepted ->
        SETTINGS_KEY_SERVICES.forEach { service ->
          update(service) { it.copy(status = keyStatus(it.masked != null, accepted[service])) }
        }
      }
    }
  }

  /** Loads the free model lists and flags saved models that are gone. Uses the network. */
  fun loadCatalog() {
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
  }

  private suspend fun status(service: KeyService, masked: String?): KeyStatus =
    keyStatus(masked != null, keyCheckHistory.accepted.first()[service])

  fun onInputChange(service: KeyService, text: String) = update(service) { it.copy(input = text) }

  /** Forgets what was typed and the last error, so the sheet of a key opens clean. */
  fun onKeySheetClosed(service: KeyService) = update(service) { it.copy(input = "", result = null) }

  fun onSave(service: KeyService) {
    val key = _state.value.keys[service]?.input?.let(::cleanKey).orEmpty()
    if (key.isEmpty()) return
    // Drop the typed key from state right away; only the local copy goes to the store.
    update(service) { it.copy(input = "") }
    keyGenerations[service] = generation(service) + 1
    viewModelScope.launch(dispatcher) {
      // First, so a new key never shows the answer given about the old one.
      keyCheckHistory.clear(service)
      keyStore.save(service, key)
      val masked = keyStore.masked(service)
      val status = status(service, masked)
      update(service) { it.copy(masked = masked, result = null, status = status) }
    }
  }

  private fun generation(service: KeyService) = keyGenerations[service] ?: 0

  fun onCheck(service: KeyService) {
    val section = _state.value.keys[service] ?: return
    if (section.masked == null || section.checking) return
    val generation = generation(service)
    update(service) { it.copy(checking = true, result = null) }
    viewModelScope.launch(dispatcher) {
      val result =
        try {
          keyChecker.check(service)
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (e: Exception) {
          KeyCheckResult.Other(e.javaClass.simpleName)
        }
      if (generation != generation(service)) {
        update(service) { it.copy(checking = false) }
        return@launch
      }
      keyCheckHistory.record(service, result)
      update(service) { it.copy(checking = false, result = result.toUi()) }
    }
  }

  /** Free catalog models that are not selected yet. */
  private fun PrefsState.withCatalog(): PrefsState =
    copy(
      catalogModels = cachedModels.filter { it !in selectedModels },
      visionCatalog = cachedVisionModels.filter { it !in visionModels },
    )

  fun onModelIdInput(text: String) {
    _state.update { it.copy(prefs = it.prefs.copy(modelIdInput = text, modelAddError = null)) }
  }

  private var addJob: Job? = null

  /** Opens or closes "Thêm model", always clean. Closing it drops an add that still waits. */
  fun onModelSheet(open: Boolean) {
    addJob?.cancel()
    _state.update {
      it.copy(prefs = it.prefs.copy(modelSheetOpen = open, modelIdInput = "", modelAddError = null))
    }
  }

  fun onAddTypedModel(kind: ModelListKind = ModelListKind.TRANSLATE) =
    addModel(_state.value.prefs.modelIdInput.trim(), kind)

  fun onAddCatalogModel(id: String, kind: ModelListKind = ModelListKind.TRANSLATE) =
    addModel(id, kind)

  /** Closes the sheet when the model was added; otherwise it stays open with the reason. */
  private fun addModel(id: String, kind: ModelListKind) {
    // Not while the sheet slides out: a second tap would hit the row that moved up.
    if (id.isEmpty() || !_state.value.prefs.modelSheetOpen || addJob?.isActive == true) return
    _state.update { it.copy(prefs = it.prefs.copy(modelAddError = null)) }
    addJob =
      viewModelScope.launch(dispatcher) {
        val result =
          try {
            modelListManager.add(id, kind)
          } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
          } catch (e: Exception) {
            AddResult.Unverified
          }
        val error =
          when (result) {
            AddResult.Added -> null
            AddResult.AlreadyInList -> ModelAddError.AlreadyInList
            AddResult.ListFull -> ModelAddError.ListFull
            AddResult.NotFound -> ModelAddError.NotFound
            AddResult.Unverified -> ModelAddError.Unverified
          }
        _state.update {
          val p = it.prefs
          it.copy(
            prefs =
              if (error == null)
                p.copy(modelSheetOpen = false, modelIdInput = "", modelAddError = null)
              else p.copy(modelAddError = error)
          )
        }
      }
  }

  fun onMoveModel(id: String, up: Boolean, kind: ModelListKind = ModelListKind.TRANSLATE) {
    viewModelScope.launch(dispatcher) { modelListManager.move(id, up, kind) }
  }

  fun onRemoveModel(id: String, kind: ModelListKind = ModelListKind.TRANSLATE) {
    viewModelScope.launch(dispatcher) { modelListManager.remove(id, kind) }
  }

  fun onThemeMode(mode: ThemeMode) {
    viewModelScope.launch(dispatcher) { settingsRepository.setThemeMode(mode) }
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

  fun onPerMinuteLimit(value: Boolean) {
    viewModelScope.launch(dispatcher) { settingsRepository.setPerMinuteLimit(value) }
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

  fun refreshCallsToday() {
    viewModelScope.launch(dispatcher) {
      val calls =
        try {
          readCallsToday()
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (e: Exception) {
          null
        }
      _state.update { it.copy(callsToday = calls) }
    }
  }

  fun onCopyVersion() {
    clipboard.setText(versionLine)
    _events.trySend(SettingsEvent.VersionCopied)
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

  fun onDownloadPack() {
    packScope.launch(dispatcher) { packManager.download() }
  }

  fun onDeletePack() {
    packScope.launch(dispatcher) { packManager.delete() }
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
          app.container.keyCheckHistory,
          app.container.settingsRepository,
          app.container.modelCatalog,
          app.container.modelListManager,
          app.container.modelAvailability,
          app.container.offlinePackManager,
          app.container.offlinePackScope,
          latencyLines = app.container.latencyLog::lines,
          clipboard = app.container.clipboard,
          readCallsToday = {
            app.container.usageCounter.usage(app.container.clock.instant()).calls
          },
          versionLine = appVersionLine(app.resources, app.container.appVersionInfo),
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
