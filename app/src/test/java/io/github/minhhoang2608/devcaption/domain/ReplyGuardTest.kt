package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ReplyGuardTest {
  private fun bad(src: String, reply: String, d: Direction = Direction.EN_VI) =
    ReplyGuard.isChatReply(src, reply, d)

  @Test
  fun chatRepliesAreRejected() {
    assertTrue(bad("K?", "Dạ, tôi đã sẵn sàng. Bạn có đoạn văn bản cần dịch không?"))
    assertTrue(bad("Hmm", "Dùng để xác nhận hoặc hỏi ý kiến."))
    assertTrue(bad("Sure thing", "một hai ba bốn năm sáu bảy tám chín"))
    assertTrue(bad("Okay then", "Bạn có văn bản nào cần dịch không?"))
    assertTrue(bad("K?", "I'm ready. Please provide the text to translate.", Direction.VI_EN))
  }

  @Test
  fun realTranslationsAreKept() {
    assertFalse(bad("Ship it.", "Cho lên luôn đi."))
    assertFalse(bad("LGTM", "LGTM"))
    assertFalse(bad("Can you translate this text?", "Bạn dịch đoạn này được không?"))
  }

  @Test
  fun longSourceIsNeverJudged() {
    assertFalse(bad("We are ready to review the text to translate today", "Tôi đã sẵn sàng"))
  }
}
