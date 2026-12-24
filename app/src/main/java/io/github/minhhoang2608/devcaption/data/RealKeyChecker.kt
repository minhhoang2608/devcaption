package io.github.minhhoang2608.devcaption.data

import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.KeyChecker
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStore
import io.github.minhhoang2608.devcaption.domain.ServiceKeyChecker
import io.github.minhhoang2608.devcaption.domain.cleanKey

/** Asks the service-specific checker about the stored or a typed key. No key means no request. */
class RealKeyChecker(
  private val keyStore: KeyStore,
  private val checkers: Map<KeyService, ServiceKeyChecker>,
) : KeyChecker {
  override suspend fun check(service: KeyService): KeyCheckResult =
    check(service, keyStore.read(service).orEmpty())

  override suspend fun check(service: KeyService, key: String): KeyCheckResult {
    val key = cleanKey(key)
    if (key.isEmpty()) return KeyCheckResult.Invalid
    val checker = checkers[service] ?: return KeyCheckResult.Other("unsupported")
    return checker.check(key)
  }
}
