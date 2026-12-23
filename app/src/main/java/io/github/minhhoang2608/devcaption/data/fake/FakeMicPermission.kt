package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.MicPermission

/** A microphone permission that tests grant and revoke through [granted]. */
class FakeMicPermission(var granted: Boolean = false) : MicPermission {
  override fun isGranted(): Boolean = granted
}
