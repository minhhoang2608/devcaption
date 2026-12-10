package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.flow.Flow

/** Model ids that OpenRouter reported as gone (404), so the UI can flag them. */
interface ModelAvailability {
  val unavailable: Flow<Set<String>>

  suspend fun markUnavailable(id: String)

  suspend fun clear(id: String)
}
