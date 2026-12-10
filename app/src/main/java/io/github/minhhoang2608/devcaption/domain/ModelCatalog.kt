package io.github.minhhoang2608.devcaption.domain

/** Source of the selectable OpenRouter model ids. */
interface ModelCatalog {
  suspend fun freeModels(): List<String>

  /** Every model id OpenRouter lists (free or not); null when the list could not be loaded. */
  suspend fun allModelIds(): Set<String>?
}
