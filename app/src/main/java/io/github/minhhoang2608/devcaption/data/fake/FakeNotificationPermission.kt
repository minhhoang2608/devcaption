package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.NotificationPermission
import io.github.minhhoang2608.devcaption.domain.NotificationPromptStore

/** A notification permission that tests grant and revoke through [granted]. */
class FakeNotificationPermission(var needsAsk: Boolean = true, var granted: Boolean = false) :
  NotificationPermission {
  override fun needsRuntimeAsk(): Boolean = needsAsk

  override fun isGranted(): Boolean = !needsAsk || granted
}

class FakeNotificationPromptStore(
  var refusedValue: Boolean = false,
  var neverRemindValue: Boolean = false,
) : NotificationPromptStore {
  override suspend fun refused() = refusedValue

  override suspend fun setRefused(value: Boolean) {
    refusedValue = value
  }

  override suspend fun neverRemind() = neverRemindValue

  override suspend fun setNeverRemind(value: Boolean) {
    neverRemindValue = value
  }
}
