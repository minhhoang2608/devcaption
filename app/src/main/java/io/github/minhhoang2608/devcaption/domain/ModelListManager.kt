package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Result of adding a typed OpenRouter model id. */
sealed interface AddResult {
  data object Added : AddResult

  /** The id is already in this list, so nothing changed. */
  data object AlreadyInList : AddResult

  /** The id is not in OpenRouter's list. */
  data object NotFound : AddResult

  /** OpenRouter's list could not be loaded, so the id was not added. */
  data object Unverified : AddResult
}

/** The two model lists of Cài đặt. */
enum class ModelListKind {
  /** "Model dịch": any length. */
  TRANSLATE,

  /** "Model xem ảnh": a main model and at most one backup. */
  VISION,
}

enum class ModelRole {
  /** The first model, tried first. */
  ACTIVE,
  BACKUP,
}

data class ModelEntry(val id: String, val role: ModelRole)

/** Gives each id of an ordered list its role. */
fun modelEntries(ids: List<String>): List<ModelEntry> =
  ids.mapIndexed { i, id -> ModelEntry(id, if (i == 0) ModelRole.ACTIVE else ModelRole.BACKUP) }

interface ModelListManager {
  /** The saved list in order of use. Never empty, no network call. */
  fun models(kind: ModelListKind): Flow<List<ModelEntry>>

  /**
   * Appends [id], picked from the free list or typed. The vision list holds two models, so there it
   * fills or replaces the backup. An id already in the list changes nothing and gives
   * [AddResult.AlreadyInList].
   */
  suspend fun add(id: String, kind: ModelListKind = ModelListKind.TRANSLATE): AddResult

  /** Moves [id] one place up or down. Returns false when unknown or already at that end. */
  suspend fun move(id: String, up: Boolean, kind: ModelListKind = ModelListKind.TRANSLATE): Boolean

  /** Removes [id]. Returns false when unknown or the last model left. */
  suspend fun remove(id: String, kind: ModelListKind = ModelListKind.TRANSLATE): Boolean

  /** Marks saved models missing from OpenRouter's list as unavailable; clears the others. */
  suspend fun refreshAvailability()
}

class RealModelListManager(
  private val settings: SettingsRepository,
  private val catalog: ModelCatalog,
  private val availability: ModelAvailability,
) : ModelListManager {
  override fun models(kind: ModelListKind): Flow<List<ModelEntry>> =
    settings.settings.map { modelEntries(it.ids(kind)) }.distinctUntilChanged()

  private fun AppSettings.ids(kind: ModelListKind): List<String> =
    when (kind) {
      ModelListKind.TRANSLATE -> models
      ModelListKind.VISION -> listOfNotNull(visionModel, visionBackupModel)
    }

  private suspend fun ids(kind: ModelListKind) = settings.settings.first().ids(kind)

  override suspend fun add(id: String, kind: ModelListKind): AddResult {
    val trimmed = id.trim()
    if (trimmed.isEmpty()) return AddResult.NotFound
    if (trimmed in ids(kind)) return AddResult.AlreadyInList
    val ids = catalog.allModelIds() ?: return AddResult.Unverified
    if (trimmed !in ids) return AddResult.NotFound
    when (kind) {
      ModelListKind.TRANSLATE -> settings.addModel(trimmed)
      ModelListKind.VISION -> settings.setVisionBackupModel(trimmed)
    }
    availability.clear(trimmed)
    return AddResult.Added
  }

  override suspend fun move(id: String, up: Boolean, kind: ModelListKind): Boolean =
    when (kind) {
      ModelListKind.TRANSLATE -> settings.moveModel(id, up)
      ModelListKind.VISION -> {
        val ids = ids(kind)
        val moved = ModelList.move(ids, id, up)
        // Two models at most, so every possible move is the swap done by picking the backup.
        if (moved != null) settings.setVisionModel(moved.first())
        moved != null
      }
    }

  override suspend fun remove(id: String, kind: ModelListKind): Boolean =
    when (kind) {
      ModelListKind.TRANSLATE -> settings.removeModel(id)
      ModelListKind.VISION -> {
        val left = ModelList.remove(ids(kind), id)
        if (left != null) {
          // Removing the main model promotes the backup, which leaves the old main as backup.
          settings.setVisionModel(left.first())
          settings.setVisionBackupModel(null)
        }
        left != null
      }
    }

  override suspend fun refreshAvailability() {
    val ids = catalog.allModelIds() ?: return
    for (model in settings.settings.first().models) {
      if (model in ids) availability.clear(model) else availability.markUnavailable(model)
    }
  }
}
