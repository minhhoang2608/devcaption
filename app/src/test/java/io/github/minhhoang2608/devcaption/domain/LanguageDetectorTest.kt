package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LanguageDetectorTest {
  @Test
  fun english() =
    assertEquals(Language.EN, LanguageDetector.detect("The deployment failed on staging."))

  @Test
  fun vietnameseDiacritics() =
    assertEquals(Language.VI, LanguageDetector.detect("Bản build bị lỗi."))

  @Test
  fun vietnameseWithoutDiacritics() =
    assertEquals(Language.VI, LanguageDetector.detect("khong co loi gi ca va no chay duoc"))

  @Test
  fun englishWithOneViToken() =
    assertEquals(Language.EN, LanguageDetector.detect("The build is la fast and stable today"))

  @Test fun blank() = assertEquals(Language.EN, LanguageDetector.detect("  "))

  @Test fun command() = assertEquals(Language.EN, LanguageDetector.detect("npm install failed"))
}
