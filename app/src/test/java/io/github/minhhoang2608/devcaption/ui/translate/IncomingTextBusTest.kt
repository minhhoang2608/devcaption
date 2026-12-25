package io.github.minhhoang2608.devcaption.ui.translate

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class IncomingTextBusTest {
  private val bus = IncomingTextBus()

  @Test
  fun publish_thenConsume_clears() {
    bus.publish("a", true)
    val item = bus.pending.value!!
    assertEquals("a", item.text)
    bus.consume(item.id)
    assertNull(bus.pending.value)
  }

  @Test
  fun consumingStaleId_keepsNewerItem() {
    bus.publish("a", true)
    val old = bus.pending.value!!
    bus.publish("b", false)
    bus.consume(old.id)
    assertEquals("b", bus.pending.value?.text)
  }

  @Test
  fun sameTextTwice_getsDifferentIds() {
    bus.publish("a", true)
    val first = bus.pending.value!!.id
    bus.publish("a", true)
    assertNotEquals(first, bus.pending.value!!.id)
  }

  @Test
  fun publish_emitsSwitchSignal_evenAfterPendingIsConsumed() = runBlocking {
    bus.publish("a", true)
    val item = bus.pending.value!!
    bus.consume(item.id)
    assertEquals(item.id, bus.switchToTranslate.first())
  }

  @Test
  fun publishSaved_doesNotEmitSwitchSignal() = runBlocking {
    bus.publishSaved(
      HistoryItem(
        source = "s",
        result = "t",
        direction = Direction.EN_VI,
        engine = "e",
        createdAt = 0,
      )
    )
    bus.publish("b", false)
    // The first signal is the text one, not the saved one.
    assertEquals(bus.pending.value!!.id, bus.switchToTranslate.first())
  }

  @Test
  fun switchSignal_publishedBeforeCollector_isDelivered() = runBlocking {
    bus.publish("a", false)
    bus.publish("b", false)
    assertEquals(listOf(bus.pending.value!!.id), bus.switchToTranslate.take(1).toList())
  }
}
