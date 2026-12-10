package io.github.minhhoang2608.devcaption.domain

/** Starts and stops the foreground service that hosts a live session. */
interface LiveServiceLauncher {
  fun startService()

  fun stopService()
}

object NoopLiveServiceLauncher : LiveServiceLauncher {
  override fun startService() = Unit

  override fun stopService() = Unit
}
