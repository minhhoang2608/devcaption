package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AudioLevelTest {
  private fun frame(samples: List<Int>): ByteArray {
    val b = ByteArray(samples.size * 2)
    samples.forEachIndexed { i, v ->
      b[2 * i] = (v and 0xFF).toByte()
      b[2 * i + 1] = ((v shr 8) and 0xFF).toByte()
    }
    return b
  }

  @Test
  fun fullScaleIsOne() {
    val f = frame(List(100) { if (it % 2 == 0) 32767 else -32767 })
    assertEquals(1f, rms(f), 0.001f)
  }

  @Test fun silenceIsZero() = assertEquals(0f, rms(ByteArray(3200)), 0f)

  @Test
  fun halfAmplitudeSineIsAboutPointThreeFive() {
    val f = frame(List(1600) { (kotlin.math.sin(2 * Math.PI * it / 40) * 0.5 * 32767).toInt() })
    assertEquals(0.354f, rms(f), 0.01f)
  }

  @Test
  fun emptyAndOddLengthDoNotCrash() {
    assertEquals(0f, rms(ByteArray(0)), 0f)
    assertEquals(0f, rms(ByteArray(3)), 0f)
  }
}
