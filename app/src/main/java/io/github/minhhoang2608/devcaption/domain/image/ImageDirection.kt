package io.github.minhhoang2608.devcaption.domain.image

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.Language
import io.github.minhhoang2608.devcaption.domain.LanguageDetector

/** Picks the translation direction from the language most of the text is written in. */
object ImageDirection {
  /** Each line votes with its letter count; a Vietnamese majority gives VI→EN, else EN→VI. */
  fun detect(lines: List<RecognizedLine>): Direction {
    var vi = 0
    var en = 0
    for (l in lines) {
      val letters = l.text.count { it.isLetter() }
      if (letters == 0) continue
      if (LanguageDetector.detect(l.text) == Language.VI) vi += letters else en += letters
    }
    return if (vi > en) Direction.VI_EN else Direction.EN_VI
  }
}
