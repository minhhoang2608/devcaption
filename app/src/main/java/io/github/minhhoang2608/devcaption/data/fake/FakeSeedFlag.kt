package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.SeedFlag

class FakeSeedFlag(var version: Int = 0) : SeedFlag {
  override suspend fun seededVersion() = version

  override suspend fun markSeeded(version: Int) {
    this.version = version
  }
}
