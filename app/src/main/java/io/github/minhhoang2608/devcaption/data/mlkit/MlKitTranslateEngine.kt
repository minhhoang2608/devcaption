package io.github.minhhoang2608.devcaption.data.mlkit

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.GlossaryApplier
import io.github.minhhoang2608.devcaption.domain.GlossaryEntry
import io.github.minhhoang2608.devcaption.domain.OfflinePackManager
import io.github.minhhoang2608.devcaption.domain.PackState
import io.github.minhhoang2608.devcaption.domain.TranslateEngine
import io.github.minhhoang2608.devcaption.domain.TranslateError
import io.github.minhhoang2608.devcaption.domain.TranslateResult
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Offline engine. Applies the glossary (`⟦G<i>⟧` mask and restore) around ML Kit. Protected code
 * segments are handled by the `ProtectedTranslateEngine` decorator, not here.
 */
class MlKitTranslateEngine(
  private val translator: OfflineTranslator,
  private val packManager: OfflinePackManager,
  private val glossary: suspend () -> List<GlossaryEntry>,
  private val timeoutMillis: Long = 10_000,
) : TranslateEngine {
  override suspend fun translate(text: String, direction: Direction): TranslateResult {
    val restored =
      withTimeoutOrNull(timeoutMillis) {
        if (packManager.state.first() !is PackState.Downloaded) {
          throw TranslateError.OfflinePackMissing
        }
        val masked = GlossaryApplier.maskForOffline(text, glossary())
        val out =
          try {
            translator.translate(masked.masked, direction)
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            throw map(e)
          }
        if (out.isBlank()) throw TranslateError.EmptyResponse
        GlossaryApplier.restoreAfterOffline(out, masked.terms)
      } ?: throw TranslateError.Timeout
    if (restored.isBlank()) throw TranslateError.EmptyResponse
    return TranslateResult(restored, TranslationSource.MLKIT)
  }

  private fun map(e: Exception): TranslateError =
    if (e is TranslateError) e
    else if (
      e.message?.contains("model", ignoreCase = true) == true &&
        e.message?.contains("download", ignoreCase = true) == true
    )
      TranslateError.OfflinePackMissing
    else TranslateError.EmptyResponse
}
