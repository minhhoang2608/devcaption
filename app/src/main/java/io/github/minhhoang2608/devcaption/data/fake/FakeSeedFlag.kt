package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.SeedFlag

class FakeSeedFlag(var seeded: Boolean = false) : SeedFlag {
  override suspend fun isSeeded() = seeded

  override suspend fun markSeeded() {
    seeded = true
  }
}
