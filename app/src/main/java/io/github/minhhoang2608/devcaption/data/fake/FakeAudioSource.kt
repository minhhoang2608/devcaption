package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.data.audio.AudioSource
import io.github.minhhoang2608.devcaption.data.audio.FRAME_BYTES
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** 440 Hz tone, one 100 ms frame per 100 ms of (virtual) time. */
class FakeAudioSource : AudioSource {
  override fun frames(): Flow<ByteArray> = flow {
    var phase = 0
    while (true) {
      delay(100)
      val frame = ByteArray(FRAME_BYTES)
      for (i in 0 until FRAME_BYTES / 2) {
        val v = (sin(2 * PI * 440 * (phase++) / 16_000) * 0.5 * 32767).toInt()
        frame[2 * i] = (v and 0xFF).toByte()
        frame[2 * i + 1] = ((v shr 8) and 0xFF).toByte()
      }
      emit(frame)
    }
  }
}
