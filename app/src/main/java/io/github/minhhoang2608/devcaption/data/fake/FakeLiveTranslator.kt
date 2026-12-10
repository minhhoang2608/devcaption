package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.CaptionBatch
import io.github.minhhoang2608.devcaption.domain.LiveContext
import io.github.minhhoang2608.devcaption.domain.LiveSentence
import io.github.minhhoang2608.devcaption.domain.LiveSource
import io.github.minhhoang2608.devcaption.domain.LiveTranslation
import io.github.minhhoang2608.devcaption.domain.LiveTranslator

/**
 * Scripted translator: returns queued results in order, then the [fixtures] text or `vi:<en>`
 * (Online).
 */
class FakeLiveTranslator(private val fixtures: Map<String, String> = emptyMap()) : LiveTranslator {
  private val scripted = ArrayDeque<LiveTranslation>()
  private val _batches = mutableListOf<CaptionBatch>()

  val batches: List<CaptionBatch>
    get() = _batches.toList()

  fun enqueue(translation: LiveTranslation) {
    scripted.addLast(translation)
  }

  override suspend fun translate(batch: CaptionBatch, context: LiveContext): LiveTranslation {
    _batches += batch
    val t =
      scripted.removeFirstOrNull()
        ?: LiveTranslation(
          batch.sentences.map { LiveSentence(it, fixtures[it] ?: "vi:$it") },
          LiveSource.Online,
        )
    t.sentences.forEach { s -> s.vietnamese?.let { context.add(s.en, it) } }
    return t
  }
}
