package io.github.minhhoang2608.devcaption.domain

/** Source of the selectable OpenRouter model ids. */
interface ModelCatalog {
  suspend fun freeModels(): List<String>
}
