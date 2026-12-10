package io.github.minhhoang2608.devcaption.ui.translate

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
}
