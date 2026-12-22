package io.github.minhhoang2608.devcaption.domain.image

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.ProtectedSegments
import io.github.minhhoang2608.devcaption.domain.ScriptedOfflineEngine
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BlockwiseOfflineEngineTest {
  @Test
  fun translatesEachBlockAloneAndKeepsBoundaries() = runTest {
    val inner = ScriptedOfflineEngine()
    val text = "One." + BlockBoundary.token(1) + "Two." + BlockBoundary.token(2) + "Three."
    val r = BlockwiseOfflineEngine(inner).translate(text, Direction.EN_VI)
    assertEquals(
      "offline:One." +
        BlockBoundary.token(1) +
        "offline:Two." +
        BlockBoundary.token(2) +
        "offline:Three.",
      r.text,
    )
    assertEquals(3, inner.calls)
  }

  @Test
  fun textWithoutBoundaryIsOneCall() = runTest {
    val inner = ScriptedOfflineEngine()
    assertEquals("offline:Hi", BlockwiseOfflineEngine(inner).translate("Hi", Direction.EN_VI).text)
    assertEquals(1, inner.calls)
  }

  @Test
  fun boundaryTokenIsMaskedAsOneSegment() {
    val masked = ProtectedSegments.mask("A" + BlockBoundary.token(7) + "B")
    assertEquals(listOf("`IMG_BLOCK_7`"), masked.segments)
  }
}
