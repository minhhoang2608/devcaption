package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.ModelAvailability
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeModelAvailability : ModelAvailability {
  private val state = MutableStateFlow<Set<String>>(emptySet())
  override val unavailable: Flow<Set<String>> = state

  override suspend fun markUnavailable(id: String) = state.update { it + id }

  override suspend fun clear(id: String) = state.update { it - id }
}
