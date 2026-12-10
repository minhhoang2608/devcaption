package io.github.minhhoang2608.devcaption.data.mlkit

import io.github.minhhoang2608.devcaption.domain.Direction

/** Thin wrapper over ML Kit on-device translation, so engines can be tested without it. */
interface OfflineTranslator {
  suspend fun translate(text: String, direction: Direction): String
}
