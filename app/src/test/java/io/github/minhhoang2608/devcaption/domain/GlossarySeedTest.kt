package io.github.minhhoang2608.devcaption.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class GlossarySeedTest {
  @Test
  fun mapsFieldsAndTreatsNoteAsOptional() {
    val e =
      GlossarySeed.parse(
        """[{"term":"deploy","translation":"triển khai","keepEnglish":true,"note":"n"},
            {"term":"requirement","translation":"yêu cầu","keepEnglish":false,"note":null},
            {"term":"x","translation":"y"}]"""
      )
    assertEquals(
      GlossaryEntry(term = "deploy", translation = "triển khai", keepEnglish = true, note = "n"),
      e[0],
    )
    assertNull(e[1].note)
    assertNull(e[2].note)
    assertEquals(false, e[2].keepEnglish)
  }

  @Test
  fun rejectsBlankOrMissingTerm() {
    assertThrows(IllegalArgumentException::class.java) { GlossarySeed.parse("""[{"term":"  "}]""") }
    assertThrows(IllegalArgumentException::class.java) {
      GlossarySeed.parse("""[{"translation":"x"}]""")
    }
  }
}
