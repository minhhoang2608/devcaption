package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.ModelCatalog

class FakeModelCatalog(
  private val models: List<String> =
    listOf(
      AppSettings.DEFAULT_MODEL,
      "google/gemma-3-27b-it:free",
      "mistralai/mistral-small-3.1-24b-instruct:free",
    )
) : ModelCatalog {
  override suspend fun freeModels(): List<String> = models
}
