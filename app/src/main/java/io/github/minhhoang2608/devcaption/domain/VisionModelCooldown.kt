package io.github.minhhoang2608.devcaption.domain

import java.time.Clock
import java.time.Duration
import java.time.Instant

/**
 * Remembers vision models that answered 429 or 5xx, in memory only: for [DEMOTION] they go to the
 * back of the order, so the next picture does not wait on a model that is busy. Lost on restart.
 */
class VisionModelCooldown(private val clock: Clock) {
  private val until = HashMap<String, Instant>()

  @Synchronized
  fun demote(model: String) {
    until[model] = clock.instant().plus(DEMOTION)
  }

  /** [models] with the models in cooldown moved behind the others; each group keeps its order. */
  @Synchronized
  fun order(models: List<String>): List<String> {
    val now = clock.instant()
    until.values.removeAll { !it.isAfter(now) }
    val (late, early) = models.partition { it in until }
    return early + late
  }

  companion object {
    val DEMOTION: Duration = Duration.ofMinutes(5)
  }
}
