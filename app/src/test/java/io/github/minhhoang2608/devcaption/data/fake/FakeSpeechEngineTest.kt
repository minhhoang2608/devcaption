package io.github.minhhoang2608.devcaption.data.fake

import app.cash.turbine.test
import io.github.minhhoang2608.devcaption.domain.SpeechEvent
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
    e.close()
    e.events(emptyFlow()).test { awaitComplete() }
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
}
