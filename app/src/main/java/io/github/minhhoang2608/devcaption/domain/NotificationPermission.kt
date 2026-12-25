package io.github.minhhoang2608.devcaption.domain

/** The POST_NOTIFICATIONS runtime permission (Android 13+). */
interface NotificationPermission {
  /** True only on Android 13+, where the system dialog exists. */
  fun needsRuntimeAsk(): Boolean

  /** True when notifications may be posted; always true below Android 13. */
  fun isGranted(): Boolean
}

/** What the app remembers about the notification permission question. */
interface NotificationPromptStore {
  /** The user refused the system dialog; the app never asks again. */
  suspend fun refused(): Boolean

  suspend fun setRefused(value: Boolean)

  /** "Không nhắc lại" on the Trực tiếp banner. */
  suspend fun neverRemind(): Boolean

  suspend fun setNeverRemind(value: Boolean)
}
