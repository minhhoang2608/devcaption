package io.github.minhhoang2608.devcaption.data.fake

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class E2eSummaryScenarioTest {
  @Test
  fun fromArgParsesFailOnceIgnoringCase() {
    assertEquals(E2eSummaryScenario.FAIL_ONCE, E2eSummaryScenario.fromArg("fail_once"))
    assertEquals(E2eSummaryScenario.FAIL_ONCE, E2eSummaryScenario.fromArg("FAIL_ONCE"))
  }

  @Test
  fun nullAndUnknownGiveNormal() {
    assertEquals(E2eSummaryScenario.NORMAL, E2eSummaryScenario.fromArg(null))
    assertEquals(E2eSummaryScenario.NORMAL, E2eSummaryScenario.fromArg("nonsense"))
  }
}
