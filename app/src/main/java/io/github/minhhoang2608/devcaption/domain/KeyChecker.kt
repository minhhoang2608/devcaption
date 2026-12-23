package io.github.minhhoang2608.devcaption.domain

sealed interface KeyCheckResult {
  data object Valid : KeyCheckResult

  data object Invalid : KeyCheckResult

  data object NoNetwork : KeyCheckResult

  data class Other(val message: String, val code: Int? = null) : KeyCheckResult
}

/** Checks a key against its service. */
interface KeyChecker {
  /** Checks the stored key. */
  suspend fun check(service: KeyService): KeyCheckResult

  /** Checks a typed [key] without storing it. */
  suspend fun check(service: KeyService, key: String): KeyCheckResult
}

/** Checks one key of one service; [RealKeyChecker] dispatches to these. */
fun interface ServiceKeyChecker {
  suspend fun check(key: String): KeyCheckResult
}
