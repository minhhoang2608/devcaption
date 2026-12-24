package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.AppVersionInfo

class FakeAppVersionInfo(
  override val versionName: String = "1.0.0-rc.7",
  override val versionCode: Long = 8,
  override val commit: String = "5cbc5f9",
) : AppVersionInfo
