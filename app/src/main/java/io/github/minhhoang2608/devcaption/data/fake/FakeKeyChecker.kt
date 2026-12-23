package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.KeyChecker
import io.github.minhhoang2608.devcaption.domain.KeyService

class FakeKeyChecker : KeyChecker {
  var result: KeyCheckResult = KeyCheckResult.Valid
  val perService: MutableMap<KeyService, KeyCheckResult> = mutableMapOf()
  val checked: MutableList<KeyService> = mutableListOf()

  override suspend fun check(service: KeyService): KeyCheckResult {
    checked += service
    return perService[service] ?: result
  }

  /** Same scripted answer; [key] is not kept. */
  override suspend fun check(service: KeyService, key: String): KeyCheckResult = check(service)
}
