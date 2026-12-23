package io.github.minhhoang2608.devcaption.service

import app.cash.turbine.test
import io.github.minhhoang2608.devcaption.data.fake.FakeLiveSessionController
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveSessionController
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class LiveNotificationUpdatesTest {
  private class MutableClock(var now: Long) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId?): Clock = this

    override fun instant(): Instant = Instant.ofEpochMilli(now)
  }

  /** The three flows the notification reads, set by hand. */
  private class Scripted :
    LiveSessionController by FakeLiveSessionController(TestScope(), emptyList()) {
    override val state = MutableStateFlow(ListenState.Listening)
    override val elapsedSeconds = MutableStateFlow(0)
    override val captions = MutableStateFlow<List<Caption>>(emptyList())
  }

  private val start = 1_798_000_000_000
  private val clock = MutableClock(start)
  private val live = Scripted()

  private fun caption(id: Long, vi: String?, interim: Boolean = false) =
    Caption(id, 0, "English $id", vi, null, interim)

  private fun tick() {
    clock.now += 1_000
    live.elapsedSeconds.value += 1
  }

  @Test
  fun newestFinalVietnameseSentenceIsUsed() {
    live.captions.value =
      listOf(
        caption(1, "Câu một."),
        caption(2, "Câu hai."),
        caption(3, null),
        caption(4, "nháp", interim = true),
      )
    assertEquals("Câu hai.", live.notificationContent(clock).caption)
    live.captions.value = listOf(caption(1, " "))
    assertNull(live.notificationContent(clock).caption)
  }

  @Test
  fun passingSecondsAreNotPosted_captionsAndStateAre() = runTest {
    live.notificationUpdates(clock).test {
      assertEquals(start, awaitItem().timerBaseMs)
      repeat(90) { tick() }
      expectNoEvents()

      live.captions.value = listOf(caption(1, "Câu một."))
      assertEquals("Câu một.", awaitItem().caption)
      live.captions.value += caption(2, null)
      expectNoEvents()

      live.state.value = ListenState.Paused
      awaitItem().let {
        assertEquals(ListenState.Paused, it.state)
        assertEquals(90, it.elapsedSeconds)
      }
      clock.now += 60_000
      expectNoEvents()

      live.state.value = ListenState.Listening
      assertEquals(start + 60_000, awaitItem().timerBaseMs)
    }
  }

  @Test
  fun aContinuedSessionMovesTheTimer() = runTest {
    live.notificationUpdates(clock).test {
      awaitItem()
      live.elapsedSeconds.value += 2_820
      assertEquals(start - 2_820_000, awaitItem().timerBaseMs)
    }
  }

  @Test
  fun toStringHidesTheCaption() {
    live.captions.value = listOf(caption(1, "Nội dung riêng"))
    assertFalse(live.notificationContent(clock).toString().contains("Nội dung riêng"))
  }
}
