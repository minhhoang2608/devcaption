package io.github.minhhoang2608.devcaption.domain

/**
 * Live captions ask every model with thinking turned off, but some providers ignore that (the reply
 * still reports reasoning tokens) and each card then waits seconds for its first text. Such a model
 * goes behind the others until the model list changes or the app restarts.
 */
class ThinkingModels(private val limit: Int = REASONING_LIMIT) {
  private var models: List<String> = emptyList()
  private val thinking = mutableSetOf<String>()

  /**
   * The model for the next live card: the first of [models] that is not [gone] and has not kept
   * thinking, else the first that is not [gone]; null when every model is gone. A changed list (the
   * owner reordered, added or removed models) starts over.
   */
  @Synchronized
  fun pick(models: List<String>, gone: Set<String>): String? {
    if (models != this.models) {
      this.models = models
      thinking.clear()
    }
    val available = models.filter { it !in gone }
    return available.firstOrNull { it !in thinking } ?: available.firstOrNull()
  }

  /** Records the reasoning tokens a reply of [model] reported (null when it reported none). */
  @Synchronized
  fun report(model: String, reasoningTokens: Int?) {
    if (reasoningTokens != null && reasoningTokens >= limit) thinking += model
  }

  companion object {
    /** Reasoning tokens from which a reply counts as thinking (a real one is hundreds). */
    const val REASONING_LIMIT = 64
  }
}
