package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ShortReplyTableTest {
  @Test
  fun fillersAndRepliesAreCovered() {
    assertEquals("Ok?", ShortReplyTable.lookup("K?"))
    assertEquals("Ok", ShortReplyTable.lookup("Okay"))
    assertEquals("Đúng không?", ShortReplyTable.lookup("Right?"))
    assertEquals("Vâng", ShortReplyTable.lookup("Yeah"))
    assertEquals("Vâng", ShortReplyTable.lookup("yeahhh."))
    assertEquals("Uh", ShortReplyTable.lookup("Uh"))
    assertEquals("Mhm", ShortReplyTable.lookup("Mmhm"))
    assertEquals("Mhm", ShortReplyTable.lookup("Mhm"))
    assertEquals("Hiểu rồi", ShortReplyTable.lookup("Got it."))
  }

  @Test
  fun otherTextIsNotCovered() {
    assertNull(ShortReplyTable.lookup("Ship it."))
    assertNull(ShortReplyTable.lookup("LGTM"))
    assertNull(ShortReplyTable.lookup("okay let's go"))
    assertNull(ShortReplyTable.lookup(""))
  }
}
