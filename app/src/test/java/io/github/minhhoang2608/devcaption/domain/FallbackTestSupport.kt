package io.github.minhhoang2608.devcaption.domain

/** Scripted online engine: one outcome per model; records the models called. */
class ScriptedModelEngine(private val outcomes: Map<String, suspend () -> TranslateResult>) :
  ModelTranslateEngine {
  val calls = mutableListOf<String>()

  override suspend fun translate(
    text: String,
    direction: Direction,
    model: String,
  ): TranslateResult {
    calls += model
    return outcomes.getValue(model)()
  }
}

class ScriptedOfflineEngine(private val ready: Boolean = true) : TranslateEngine {
  var calls = 0

  override suspend fun translate(text: String, direction: Direction): TranslateResult {
    calls++
    if (!ready) throw TranslateError.OfflinePackMissing
    return TranslateResult("offline:$text", TranslationSource.MLKIT)
  }
}
