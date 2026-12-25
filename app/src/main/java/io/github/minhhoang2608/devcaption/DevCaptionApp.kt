package io.github.minhhoang2608.devcaption

import android.app.Application

class DevCaptionApp : Application() {
  /** Settable inside the module so tests can swap in a container that uses the Fakes. */
  lateinit var container: AppContainer
    internal set

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this, isE2E = BuildConfig.E2E)
    container.seedGlossary()
    container.commitPendingSessionDeletes()
    container.sessionRecordingObserver.start()
  }
}
