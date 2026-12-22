package io.github.minhhoang2608.devcaption.data.image

import io.github.minhhoang2608.devcaption.domain.image.TextBox
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MlKitTextRecognizerMappingTest {
  @Test
  fun numbersFromOneInOrderAndSkipsBoxlessAndBlank() {
    val out =
      MlKitTextRecognizer.toRecognizedLines(
        listOf(
          LineData("a", TextBox(1, 2, 3, 4)),
          LineData("nobox", null),
          LineData("   ", TextBox(0, 0, 1, 1)),
          LineData("b", TextBox(5, 6, 7, 8)),
        )
      )
    assertEquals(listOf(1, 2), out.map { it.index })
    assertEquals(listOf("a", "b"), out.map { it.text })
    assertEquals(TextBox(5, 6, 7, 8), out[1].box)
  }
}
