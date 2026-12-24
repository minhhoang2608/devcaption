package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStore

/** Test store that returns keys exactly as given (no cleaning), to reach the bad-header paths. */
class RawKeyStore(private val keys: Map<KeyService, String>) : KeyStore {
  override suspend fun save(service: KeyService, key: String) = Unit

  override suspend fun hasKey(service: KeyService) = keys.containsKey(service)

  override suspend fun masked(service: KeyService): String? = keys[service]?.let { "…" }

  override suspend fun read(service: KeyService): String? = keys[service]

  override suspend fun delete(service: KeyService) = Unit
}
