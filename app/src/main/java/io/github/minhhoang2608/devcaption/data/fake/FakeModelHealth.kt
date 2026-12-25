package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.ModelHealth
import io.github.minhhoang2608.devcaption.domain.ModelHealthState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Skips exactly the models in [skipped]; records the calls. */
class FakeModelHealth(val skipped: MutableSet<String> = mutableSetOf()) : ModelHealth {
  val successes = mutableListOf<String>()
  val failures = mutableListOf<Triple<String, Int?, Boolean>>()
  override val states: StateFlow<Map<String, ModelHealthState>> = MutableStateFlow(emptyMap())

  override fun isSkipped(model: String) = model in skipped

  override fun recordSuccess(model: String) {
    successes += model
  }

  override fun recordFailure(model: String, status: Int?, timeout: Boolean) {
    failures += Triple(model, status, timeout)
  }
}
