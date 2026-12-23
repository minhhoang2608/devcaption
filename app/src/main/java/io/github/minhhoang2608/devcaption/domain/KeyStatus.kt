package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.flow.Flow

/** What Cài đặt says about one API key without asking its service again. */
enum class KeyStatus {
  VALID,
  MISSING,
  INVALID,
  UNCHECKED,
}

/** [accepted] is the answer of the last check, null when the saved key was never checked. */
fun keyStatus(hasKey: Boolean, accepted: Boolean?): KeyStatus =
  when {
    !hasKey -> KeyStatus.MISSING
    accepted == null -> KeyStatus.UNCHECKED
    accepted -> KeyStatus.VALID
    else -> KeyStatus.INVALID
  }

/**
 * Remembers the last answer each service gave about the saved key. Holds no key, not even a
 * shortened one, and never calls the network.
 */
interface KeyCheckHistory {
  /** True = accepted, false = rejected. A service without an entry was never checked. */
  val accepted: Flow<Map<KeyService, Boolean>>

  /**
   * Stores [KeyCheckResult.Valid] and [KeyCheckResult.Invalid]. The other results say nothing about
   * the key (no network, server error), so they keep the previous answer.
   */
  suspend fun record(service: KeyService, result: KeyCheckResult)

  /** Forgets the answer. Call it before saving a new key. */
  suspend fun clear(service: KeyService)
}
