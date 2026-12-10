package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.flow.StateFlow

enum class ListenState {
  Idle,
  Listening,
  Paused,
}

enum class CaptionSource {
  Online,
  Offline,
}

data class Caption(
  val id: Long,
  val speakerIndex: Int,
  val english: String,
  val vietnamese: String?,
  val source: CaptionSource?,
  val isInterim: Boolean,
)

/** Drives a live-caption session. Functions are non-suspend so the UI can call them directly. */
interface LiveSessionController {
  val state: StateFlow<ListenState>
  val elapsedSeconds: StateFlow<Int>
  val audioLevel: StateFlow<Float>
  val captions: StateFlow<List<Caption>>

  fun start()

  fun stop()

  fun pause()

  fun resume()
}
