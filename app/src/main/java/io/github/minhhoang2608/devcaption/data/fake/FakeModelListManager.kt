package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.ModelAvailability
import io.github.minhhoang2608.devcaption.domain.ModelListManager
import io.github.minhhoang2608.devcaption.domain.RealModelListManager
import io.github.minhhoang2608.devcaption.domain.SettingsRepository

/** Same contract as the real manager over a fixed id set (null = list unreachable); no network. */
class FakeModelListManager(
  settings: SettingsRepository,
  availability: ModelAvailability,
  known: Set<String>? = DEFAULT_KNOWN,
) :
  ModelListManager by RealModelListManager(
    settings,
    FakeModelCatalog(allIds = known),
    availability,
  )

private val DEFAULT_KNOWN =
  setOf(
    AppSettings.DEFAULT_MODEL,
    "google/gemma-3-27b-it:free",
    "mistralai/mistral-small-3.1-24b-instruct:free",
    "openai/gpt-4o-mini",
    AppSettings.DEFAULT_VISION_MODEL,
    AppSettings.DEFAULT_VISION_BACKUP_MODEL,
  )
