package io.github.minhhoang2608.devcaption.data.audio

import kotlinx.coroutines.flow.Flow

/** Bytes per 100 ms frame of PCM16 LE mono 16 kHz audio. */
const val FRAME_BYTES = 3200

/** Microphone-like source. Cold: collecting starts capture, cancelling releases it. */
interface AudioSource {
  fun frames(): Flow<ByteArray>
}
