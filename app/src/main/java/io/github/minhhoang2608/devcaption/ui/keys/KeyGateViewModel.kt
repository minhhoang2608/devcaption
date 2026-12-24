package io.github.minhhoang2608.devcaption.ui.keys

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.KeyCheckHistory
import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.KeyChecker
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStore
import io.github.minhhoang2608.devcaption.domain.cleanKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A string resource with its arguments; resolve it with `stringResource(res, *args)`. */
data class KeyGateMessage(@StringRes val res: Int, val args: List<Any> = emptyList())

sealed interface KeyGateState {
  data object Loading : KeyGateState

  data object Ready : KeyGateState

  /** The screen can't be used until the [missing] keys are saved. */
  sealed interface NeedsKey : KeyGateState {
    val missing: Set<KeyService>
  }

  data class Missing(override val missing: Set<KeyService>) : NeedsKey

  /** The typed key of [service] is being checked. */
  data class Saving(override val missing: Set<KeyService>, val service: KeyService) : NeedsKey

  /** The typed key of [service] was not saved; [keptInput] is the text to leave in the field. */
  data class Error(
    override val missing: Set<KeyService>,
    val service: KeyService,
    val message: KeyGateMessage,
    val keptInput: String,
  ) : NeedsKey {
    /** Never prints the typed key. */
    override fun toString(): String =
      "Error(missing=$missing, service=$service, message=$message, " +
        "keptInput=<${keptInput.length} chars>)"
  }
}

/**
 * Tells whether every key a screen needs is saved, and saves a key typed on that screen. While
 * [translatesOffline] is true the OpenRouter key is not needed. When [anyOf] is not empty, one
 * saved key of it is enough too. Call [refresh] after returning from Cài đặt.
 */
class KeyGateViewModel(
  private val keyStore: KeyStore,
  private val required: Set<KeyService>,
  private val keyChecker: KeyChecker,
  private val keyCheckHistory: KeyCheckHistory,
  translatesOffline: Flow<Boolean>,
  private val anyOf: List<KeyService> = emptyList(),
) : ViewModel() {
  /** The last [saveAndCheck]. Not a data class, so it never prints the typed key. */
  private sealed interface Attempt {
    val service: KeyService

    class Running(override val service: KeyService) : Attempt

    class Failed(override val service: KeyService, val message: KeyGateMessage, val input: String) :
      Attempt
  }

  /** The text in the key field. Only in memory: a key must not reach the saved instance state. */
  var input by mutableStateOf("")

  private val unsaved = MutableStateFlow<Set<KeyService>?>(null)
  private val offline = MutableStateFlow<Boolean?>(null)
  private val attempt = MutableStateFlow<Attempt?>(null)

  private val _state = MutableStateFlow<KeyGateState>(KeyGateState.Loading)
  val state: StateFlow<KeyGateState> = _state.asStateFlow()

  init {
    viewModelScope.launch { translatesOffline.collect { offline.value = it } }
    viewModelScope.launch { combine(unsaved, offline, attempt, ::gateState).collect(_state) }
    refresh()
  }

  fun refresh() {
    viewModelScope.launch { loadUnsaved() }
  }

  /** Checks the typed [key] and saves it only when [service] accepts it. */
  fun saveAndCheck(service: KeyService, key: String) {
    if (attempt.value is Attempt.Running) return
    attempt.value = Attempt.Running(service)
    viewModelScope.launch {
      val trimmed = cleanKey(key)
      val result =
        try {
          val answer =
            if (trimmed.isEmpty()) KeyCheckResult.Invalid else keyChecker.check(service, trimmed)
          if (answer == KeyCheckResult.Valid) save(service, trimmed)
          answer
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          // Only the type: the message of an HTTP header error can quote the key.
          KeyCheckResult.Other(e.javaClass.simpleName)
        }
      if (result == KeyCheckResult.Valid) loadUnsaved()
      attempt.value = result.errorMessage()?.let { Attempt.Failed(service, it, key) }
    }
  }

  private suspend fun save(service: KeyService, key: String) {
    // First, so a new key never shows the answer given about an old one.
    keyCheckHistory.clear(service)
    keyStore.save(service, key)
    keyCheckHistory.record(service, KeyCheckResult.Valid)
  }

  private suspend fun loadUnsaved() {
    var left = required.filterNot { keyStore.hasKey(it) }.toSet()
    // One saved key of [anyOf] is enough; otherwise the first one is asked for.
    if (anyOf.isNotEmpty() && anyOf.none { keyStore.hasKey(it) }) left = left + anyOf.first()
    // Another key is asked for now, or none.
    if (left != unsaved.value) input = ""
    unsaved.value = left
    // The key was saved somewhere else: forget the text that was refused here.
    attempt.update { if (it is Attempt.Failed && it.service !in left) null else it }
  }

  private fun gateState(
    unsaved: Set<KeyService>?,
    offline: Boolean?,
    attempt: Attempt?,
  ): KeyGateState {
    if (unsaved == null) return KeyGateState.Loading
    // Don't ask for a key before knowing whether it is needed.
    if (KeyService.OPENROUTER in unsaved && offline == null) return KeyGateState.Loading
    val missing = if (offline == true) unsaved - KeyService.OPENROUTER else unsaved
    return when {
      missing.isEmpty() -> KeyGateState.Ready
      attempt == null || attempt.service !in missing -> KeyGateState.Missing(missing)
      attempt is Attempt.Failed ->
        KeyGateState.Error(missing, attempt.service, attempt.message, attempt.input)
      else -> KeyGateState.Saving(missing, attempt.service)
    }
  }
}

/** The same sentences as in Cài đặt; null when the key is valid. */
private fun KeyCheckResult.errorMessage(): KeyGateMessage? =
  when (this) {
    KeyCheckResult.Valid -> null
    KeyCheckResult.Invalid -> KeyGateMessage(R.string.key_invalid)
    KeyCheckResult.NoNetwork -> KeyGateMessage(R.string.key_no_network)
    is KeyCheckResult.Other ->
      if (code != null) KeyGateMessage(R.string.key_other_error, listOf(code, message))
      else KeyGateMessage(R.string.key_other_error_no_code, listOf(message))
  }
