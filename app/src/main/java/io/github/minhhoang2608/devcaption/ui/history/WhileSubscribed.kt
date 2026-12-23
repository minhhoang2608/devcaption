package io.github.minhhoang2608.devcaption.ui.history

import kotlinx.coroutines.flow.SharingCommand
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map

/**
 * Shares while the screen is subscribed, and 5 s longer. If [forget] is true by then, the state
 * goes back to its initial value: "nothing saved yet" may be wrong when the user comes back, and
 * would flash before the list is read again.
 */
internal fun whileSubscribed(forget: () -> Boolean) = SharingStarted { subscriptionCount ->
  SharingStarted.WhileSubscribed(5_000).command(subscriptionCount).map {
    if (it == SharingCommand.STOP && forget()) SharingCommand.STOP_AND_RESET_REPLAY_CACHE else it
  }
}
