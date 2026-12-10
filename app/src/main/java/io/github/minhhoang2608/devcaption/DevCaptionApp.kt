package io.github.minhhoang2608.devcaption

import android.app.Application

class DevCaptionApp : Application() {
  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this, isE2E = BuildConfig.E2E)
    container.seedGlossary()
    container.sessionRecordingObserver.start()
  }
}
