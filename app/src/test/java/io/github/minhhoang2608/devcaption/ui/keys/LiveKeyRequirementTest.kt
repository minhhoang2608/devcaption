package io.github.minhhoang2608.devcaption.ui.keys

import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import org.junit.Assert.assertEquals
import org.junit.Test

class LiveKeyRequirementTest {
  @Test
  fun everySource() {
    assertEquals(
      KeyRequirement(setOf(KeyService.DEEPGRAM)),
      liveKeyRequirement(SpeechSource.DEEPGRAM),
    )
    assertEquals(KeyRequirement(setOf(KeyService.SONIOX)), liveKeyRequirement(SpeechSource.SONIOX))
    assertEquals(
      KeyRequirement(emptySet(), listOf(KeyService.DEEPGRAM, KeyService.SONIOX)),
      liveKeyRequirement(SpeechSource.AUTO),
    )
  }
}
