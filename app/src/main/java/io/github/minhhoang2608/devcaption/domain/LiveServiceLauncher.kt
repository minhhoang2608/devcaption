package io.github.minhhoang2608.devcaption.domain

/** Starts and stops the foreground service that hosts a live session. */
interface LiveServiceLauncher {
  fun startService()

  fun stopService()

  /** Posts the "Đang nghe" notification again, e.g. after the permission was granted. */
  fun repostNotification() = Unit
}

object NoopLiveServiceLauncher : LiveServiceLauncher {
  override fun startService() = Unit

  override fun stopService() = Unit

  override fun repostNotification() = Unit
}
