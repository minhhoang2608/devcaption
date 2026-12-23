package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.ReadinessChecker
import io.github.minhhoang2608.devcaption.domain.ReadinessInput
import io.github.minhhoang2608.devcaption.domain.ReadinessRow
import io.github.minhhoang2608.devcaption.domain.readinessRows
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Same rule as the real checker over a settable [input]; everything is ready by default. Like the
 * real one, a new [input] shows only after [refresh].
 */
class FakeReadinessChecker(var input: ReadinessInput = ReadinessInput()) : ReadinessChecker {
  private val current = MutableStateFlow(input)

  /** How many times [refresh] was called. */
  var refreshCount = 0
    private set

  override val rows: Flow<List<ReadinessRow>> =
    current.map { readinessRows(it) }.distinctUntilChanged()

  override fun refresh() {
    refreshCount++
    current.value = input
  }
}
