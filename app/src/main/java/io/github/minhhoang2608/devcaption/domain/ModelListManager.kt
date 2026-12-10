package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.flow.first

/** Result of adding a typed OpenRouter model id. */
sealed interface AddResult {
  data object Added : AddResult

  /** The id is not in OpenRouter's list. */
  data object NotFound : AddResult

  /** OpenRouter's list could not be loaded, so the id was not added. */
  data object Unverified : AddResult
}

interface ModelListManager {
  suspend fun add(id: String): AddResult

  /** Marks saved models missing from OpenRouter's list as unavailable; clears the others. */
  suspend fun refreshAvailability()
}

class RealModelListManager(
  private val settings: SettingsRepository,
  private val catalog: ModelCatalog,
  private val availability: ModelAvailability,
) : ModelListManager {
  override suspend fun add(id: String): AddResult {
    val trimmed = id.trim()
    if (trimmed.isEmpty()) return AddResult.NotFound
    val ids = catalog.allModelIds() ?: return AddResult.Unverified
    if (trimmed !in ids) return AddResult.NotFound
    settings.addModel(trimmed)
    availability.clear(trimmed)
    return AddResult.Added
  }

  override suspend fun refreshAvailability() {
    val ids = catalog.allModelIds() ?: return
    for (model in settings.settings.first().models) {
      if (model in ids) availability.clear(model) else availability.markUnavailable(model)
    }
  }
}
