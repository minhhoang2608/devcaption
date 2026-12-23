package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.KeyCheckHistory
import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.KeyService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Keeps the answers in memory only. */
class FakeKeyCheckHistory(initial: Map<KeyService, Boolean> = emptyMap()) : KeyCheckHistory {
  private val state = MutableStateFlow(initial)
  override val accepted: Flow<Map<KeyService, Boolean>> = state

  override suspend fun record(service: KeyService, result: KeyCheckResult) {
    when (result) {
      KeyCheckResult.Valid -> state.update { it + (service to true) }
      KeyCheckResult.Invalid -> state.update { it + (service to false) }
      KeyCheckResult.NoNetwork,
      is KeyCheckResult.Other -> Unit
    }
  }

  override suspend fun clear(service: KeyService) = state.update { it - service }
}
