package io.github.minhhoang2608.devcaption.domain

sealed interface KeyCheckResult {
  data object Valid : KeyCheckResult

  data object Invalid : KeyCheckResult

  data object NoNetwork : KeyCheckResult

  data class Other(val message: String) : KeyCheckResult
}

/** Checks a stored key against its service. */
interface KeyChecker {
  suspend fun check(service: KeyService): KeyCheckResult
}
