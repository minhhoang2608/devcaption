package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.SpeechEngine
import io.github.minhhoang2608.devcaption.domain.SpeechEvent
import io.github.minhhoang2608.devcaption.domain.SpeechFailureKind
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow

/** Scripted engine without a microphone. The audio input is ignored. */
class FakeSpeechEngine(
  private val script: List<Step> = DEFAULT_SCRIPT,
  /** When true, [events] stays open after the last step until [close], like a real socket. */
  private val holdOpen: Boolean = false,
) : SpeechEngine {
  data class Step(val delayMs: Long, val event: SpeechEvent)

  @Volatile private var closed = false
  private val closedFlag = MutableStateFlow(false)

  override fun events(audio: Flow<ByteArray>): Flow<SpeechEvent> = flow {
    closed = false
    closedFlag.value = false
    for (s in script) {
      if (closed) return@flow
      delay(s.delayMs)
      if (closed) return@flow
      emit(s.event)
    }
    if (holdOpen) closedFlag.first { it }
  }

  override fun close() {
    closed = true
    closedFlag.value = true
  }

  companion object {
    /**
     * A factory whose first engine emits a final and then drops with a retryable failure; later
     * engines play [then].
     */
    fun droppingOnce(then: List<Step> = DEFAULT_SCRIPT): () -> SpeechEngine {
      var n = 0
      return {
        if (n++ == 0)
          FakeSpeechEngine(
            listOf(
              Step(500, SpeechEvent.Final("Before the drop.", 0)),
              Step(100, SpeechEvent.Failed("network", SpeechFailureKind.Network)),
            )
          )
        else FakeSpeechEngine(then)
      }
    }

    /** An engine that fails with [kind] after [delayMs]. */
    fun failing(kind: SpeechFailureKind, reason: String = "failed", delayMs: Long = 0) =
      FakeSpeechEngine(listOf(Step(delayMs, SpeechEvent.Failed(reason, kind))))

    val DEFAULT_SCRIPT =
      listOf(
        Step(1000, SpeechEvent.Interim("Can we move the release")),
        Step(3000, SpeechEvent.Final("Can we move the release to Thursday?", 0)),
        Step(1000, SpeechEvent.Final("Sure, Thursday works for me.", 1)),
      )
  }
}
