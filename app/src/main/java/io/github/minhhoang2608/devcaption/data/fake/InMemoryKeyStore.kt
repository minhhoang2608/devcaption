package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStore
import io.github.minhhoang2608.devcaption.domain.cleanKey
import io.github.minhhoang2608.devcaption.domain.maskKey
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Keeps keys in memory only. [initial] is for E2E pre-fill with dummy values. */
class InMemoryKeyStore(initial: Map<KeyService, String> = emptyMap()) : KeyStore {
  private val mutex = Mutex()
  private val keys = initial.toMutableMap()

  override suspend fun save(service: KeyService, key: String) =
    mutex.withLock { keys[service] = cleanKey(key) }

  override suspend fun hasKey(service: KeyService): Boolean =
    mutex.withLock { keys.containsKey(service) }

  override suspend fun masked(service: KeyService): String? =
    mutex.withLock { keys[service]?.let(::cleanKey)?.let(::maskKey) }

  override suspend fun read(service: KeyService): String? =
    mutex.withLock { keys[service]?.let(::cleanKey)?.ifEmpty { null } }

  override suspend fun delete(service: KeyService) =
    mutex.withLock {
      keys.remove(service)
      Unit
    }

  override fun toString(): String = "InMemoryKeyStore(services=${keys.keys.sorted()})"
}
