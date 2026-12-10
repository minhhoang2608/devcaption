package io.github.minhhoang2608.devcaption.data.audio

import android.Manifest
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.annotation.RequiresPermission
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

/** Real capture with [AudioRecord]; the caller must hold RECORD_AUDIO. */
class AudioRecordSource @RequiresPermission(Manifest.permission.RECORD_AUDIO) constructor() :
  AudioSource {
  @android.annotation.SuppressLint("MissingPermission")
  override fun frames(): Flow<ByteArray> =
    flow {
        val record = createRecord()
        try {
          record.startRecording()
          val ctx = currentCoroutineContext()
          while (true) {
            ctx.ensureActive()
            val frame = ByteArray(FRAME_BYTES)
            var read = 0
            while (read < FRAME_BYTES) {
              val n = record.read(frame, read, FRAME_BYTES - read)
              if (n <= 0) throw IllegalStateException("AudioRecord read failed: $n")
              read += n
            }
            emit(frame)
          }
        } finally {
          runCatching { record.stop() }
          record.release()
        }
      }
      .flowOn(Dispatchers.IO)

  @RequiresPermission(Manifest.permission.RECORD_AUDIO)
  private fun createRecord(): AudioRecord {
    val min =
      AudioRecord.getMinBufferSize(
        SAMPLE_RATE,
        AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
      )
    val size = maxOf(min, FRAME_BYTES * 4)
    for (source in
      intArrayOf(MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC)) {
      val r =
        AudioRecord(
          source,
          SAMPLE_RATE,
          AudioFormat.CHANNEL_IN_MONO,
          AudioFormat.ENCODING_PCM_16BIT,
          size,
        )
      if (r.state == AudioRecord.STATE_INITIALIZED) return r
      r.release()
    }
    throw IllegalStateException("AudioRecord could not be initialised")
  }

  private companion object {
    const val SAMPLE_RATE = 16_000
  }
}
