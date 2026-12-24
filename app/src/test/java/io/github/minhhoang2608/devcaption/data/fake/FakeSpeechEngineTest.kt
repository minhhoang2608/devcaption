package io.github.minhhoang2608.devcaption.data.fake

import app.cash.turbine.test
import io.github.minhhoang2608.devcaption.domain.SpeechEvent
import io.github.minhhoang2608.devcaption.domain.SpeechFailureKind
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FakeSpeechEngineTest {
  @Test
  fun defaultScriptEmitsInterimThenFinalInOrder() = runTest {
    FakeSpeechEngine().events(emptyFlow()).test {
      assertEquals(SpeechEvent.Interim("Can we move the release"), awaitItem())
      assertEquals(SpeechEvent.Final("Can we move the release to Thursday?", 0), awaitItem())
      assertEquals(SpeechEvent.Final("Sure, Thursday works for me.", 1), awaitItem())
      awaitComplete()
    }
  }

  @Test
  fun delaysUseVirtualTime() = runTest {
    val e = FakeSpeechEngine()
    e.events(emptyFlow()).test {
      repeat(3) { awaitItem() }
      awaitComplete()
    }
    assertEquals(FakeSpeechEngine.DEFAULT_SCRIPT.sumOf { it.delayMs }, currentTime)
  }

  @Test
  fun customScriptIsReplayed() = runTest {
    val ev = SpeechEvent.Failed("boom")
    FakeSpeechEngine(listOf(FakeSpeechEngine.Step(10, ev))).events(emptyFlow()).test {
      assertEquals(ev, awaitItem())
      awaitComplete()
    }
  }

  @Test
  fun closeStopsEmission() = runTest {
    val e = FakeSpeechEngine()
    e.events(emptyFlow()).test {
      assertEquals(SpeechEvent.Interim("Can we move the release"), awaitItem())
      e.close()
      awaitComplete()
    }
  }

  @Test
  fun scriptReplaysAfterCloseWhenNewEventsStarts() = runTest {
    val e = FakeSpeechEngine()
    e.close()
    e.events(emptyFlow()).test {
      assertEquals(SpeechEvent.Interim("Can we move the release"), awaitItem())
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun defaultScriptTiming() {
    assertEquals(listOf(1000L, 3000L, 1000L), FakeSpeechEngine.DEFAULT_SCRIPT.map { it.delayMs })
  }

  @Test
  fun holdOpen_keepsFlowOpenAfterLastStep_untilClose() = runTest {
    val e = FakeSpeechEngine(holdOpen = true)
    e.events(emptyFlow()).test {
      repeat(3) { awaitItem() }
      expectNoEvents()
      testScheduler.advanceTimeBy(60_000)
      expectNoEvents()
      e.close()
      awaitComplete()
    }
  }

  @Test
  fun finiteScript_completesByDefault() = runTest {
    FakeSpeechEngine().events(emptyFlow()).test {
      repeat(3) { awaitItem() }
      awaitComplete()
    }
  }

  @Test
  fun keepAliveIsHarmlessNoOp() = runTest {
    val e = FakeSpeechEngine()
    e.keepAlive()
    e.events(emptyFlow()).test {
      repeat(3) { awaitItem() }
      awaitComplete()
    }
  }

  @Test
  fun emitsEachFailureKindWhenScripted() = runTest {
    for (kind in SpeechFailureKind.values()) {
      FakeSpeechEngine.failing(kind, "x", delayMs = 5).events(emptyFlow()).test {
        assertEquals(SpeechEvent.Failed("x", kind), awaitItem())
        awaitComplete()
      }
    }
  }
}
