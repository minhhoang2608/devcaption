package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.data.audio.FRAME_BYTES
import io.github.minhhoang2608.devcaption.domain.rms
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FakeAudioSourceTest {
  @Test
  fun emitsFramesEvery100ms() = runTest {
    val frames = FakeAudioSource().frames().take(5).toList()
    assertEquals(5, frames.size)
    assertTrue(frames.all { it.size == FRAME_BYTES && rms(it) > 0f })
    assertEquals(500, testScheduler.currentTime)
  }
}
