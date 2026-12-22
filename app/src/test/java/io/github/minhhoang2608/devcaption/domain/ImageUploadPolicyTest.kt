package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ImageUploadPolicyTest {
  @Test
  fun allowsOnlyWithConsentOnlineAndOpenRouter() {
    for (c in VisionAiConsent.entries) {
      for (offline in listOf(false, true)) {
        for (mlkit in listOf(false, true)) {
          val expected = c == VisionAiConsent.ALLOWED && !offline && !mlkit
          assertEquals(
            expected,
            ImageUploadPolicy.canSend(AppSettings(visionAiConsent = c), offline, mlkit),
            "$c offline=$offline mlkit=$mlkit",
          )
        }
      }
    }
  }
}
