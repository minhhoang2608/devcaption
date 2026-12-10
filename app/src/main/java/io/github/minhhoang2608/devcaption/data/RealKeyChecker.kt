package io.github.minhhoang2608.devcaption.data

import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.KeyChecker
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStore
import io.github.minhhoang2608.devcaption.domain.ServiceKeyChecker

/** Reads the stored key and asks the service-specific checker. No key means no request. */
class RealKeyChecker(
  private val keyStore: KeyStore,
  private val checkers: Map<KeyService, ServiceKeyChecker>,
) : KeyChecker {
  override suspend fun check(service: KeyService): KeyCheckResult {
    val key = keyStore.read(service)?.takeIf { it.isNotBlank() } ?: return KeyCheckResult.Invalid
    val checker = checkers[service] ?: return KeyCheckResult.Other("unsupported")
    return checker.check(key)
  }
}
