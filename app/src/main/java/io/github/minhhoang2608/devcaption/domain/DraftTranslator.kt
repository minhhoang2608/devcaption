package io.github.minhhoang2608.devcaption.domain

import kotlin.coroutines.cancellation.CancellationException

/**
 * Instant on-device translation shown on a live caption until the real translation arrives. Null
 * when there is none (no offline pack, an engine error); a draft is never required.
 */
fun interface DraftTranslator {
  suspend fun draft(english: String): String?
}

/** No drafts: the E2E build and tests that do not care. */
object NoDraftTranslator : DraftTranslator {
  override suspend fun draft(english: String): String? = null
}

/**
 * Drafts with [engine] (ML Kit with protected segments and the glossary); any failure is no draft.
 */
class EngineDraftTranslator(private val engine: TranslateEngine) : DraftTranslator {
  override suspend fun draft(english: String): String? =
    try {
      engine.translate(english, Direction.EN_VI).text.takeIf { it.isNotBlank() }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      null
    }
}
