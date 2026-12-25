package io.github.minhhoang2608.devcaption.domain

import java.time.Clock
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** What the live captions know about one model's recent replies. */
data class ModelHealthState(
  val lastStatus: Int? = null,
  val consecutiveFailures: Int = 0,
  val consecutive4xx: Int = 0,
  val skippedUntil: Instant? = null,
)

/** Skips a live-caption model for a while after it answered 4xx several times in a row. */
interface ModelHealth {
  val states: StateFlow<Map<String, ModelHealthState>>

  fun isSkipped(model: String): Boolean

  /** An HTTP 2xx reply arrived from [model]. */
  fun recordSuccess(model: String)

  /** An attempt on [model] failed with [status] (null: none) or a [timeout]. */
  fun recordFailure(model: String, status: Int?, timeout: Boolean)
}

/** Never skips; the default for callers that do not track model health. */
object NoModelHealth : ModelHealth {
  override val states: StateFlow<Map<String, ModelHealthState>> = MutableStateFlow(emptyMap())

  override fun isSkipped(model: String) = false

  override fun recordSuccess(model: String) = Unit

  override fun recordFailure(model: String, status: Int?, timeout: Boolean) = Unit
}

/**
 * In memory only (lost on restart). A 4xx other than 401 (key problem) and 408 (timeout) counts;
 * [STREAK] in a row skip the model for [SKIP]. Any other failure breaks the streak, a success
 * clears everything. After the skip the model is tried once more: another 4xx skips it again.
 */
class RealModelHealth(private val clock: Clock) : ModelHealth {
  private val flow = MutableStateFlow<Map<String, ModelHealthState>>(emptyMap())
  override val states: StateFlow<Map<String, ModelHealthState>> = flow

  @Synchronized
  override fun isSkipped(model: String): Boolean {
    val until = flow.value[model]?.skippedUntil ?: return false
    return clock.instant().isBefore(until)
  }

  @Synchronized
  override fun recordSuccess(model: String) {
    flow.value = flow.value + (model to ModelHealthState(lastStatus = 200))
  }

  @Synchronized
  override fun recordFailure(model: String, status: Int?, timeout: Boolean) {
    val old = flow.value[model] ?: ModelHealthState()
    val counts = !timeout && status != null && status in 400..499 && status != 401 && status != 408
    val streak = if (counts) old.consecutive4xx + 1 else 0
    val until =
      if (streak >= STREAK) clock.instant().plus(SKIP) else if (counts) old.skippedUntil else null
    flow.value =
      flow.value +
        (model to
          ModelHealthState(
            lastStatus = status,
            consecutiveFailures = old.consecutiveFailures + 1,
            consecutive4xx = streak,
            skippedUntil = until,
          ))
  }

  companion object {
    const val STREAK = 3
    val SKIP: Duration = Duration.ofMinutes(10)
  }
}
