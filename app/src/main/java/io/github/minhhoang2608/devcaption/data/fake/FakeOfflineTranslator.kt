package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.data.mlkit.OfflineTranslator
import io.github.minhhoang2608.devcaption.domain.Direction
import kotlinx.coroutines.awaitCancellation

/** Scripted [OfflineTranslator]: a fixed reply, a failure, a hang, or an echo of the input. */
class FakeOfflineTranslator : OfflineTranslator {
  var reply: ((String) -> String)? = null
  var failure: Throwable? = null
  var hang = false
  var calls = 0
    private set

  var lastInput: String? = null
    private set

  var lastDirection: Direction? = null
    private set

  override suspend fun translate(text: String, direction: Direction): String {
    calls++
    lastInput = text
    lastDirection = direction
    if (hang) awaitCancellation()
    failure?.let { throw it }
    return reply?.invoke(text) ?: text
  }
}
