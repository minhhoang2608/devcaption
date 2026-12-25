package io.github.minhhoang2608.devcaption.domain

/** The (shortened) reply a real phone got for a one-speaker tutorial, with raw Markdown. */
object SummaryFixtures {
  const val PHONE_REPLY =
    "**Chủ đề cuộc họp:** Hướng dẫn dùng terminal\n" +
      "**Các ý chính:**\n" +
      "*   Mở terminal và chạy lệnh\n" +
      "*   Mọi thứ khác hoàn toàn miễn phí\n" +
      "1. Cài đặt\n" +
      "2) Chạy thử\n" +
      "**Số liệu:**\n" +
      "*   Ký hiệu định dạng: ⟦số⟧ (không có số liệu cần giữ nguyên)\n" +
      "**Câu hỏi còn mở:** Không có câu hỏi nào được nêu rõ."

  /** A reply where tasks, figures and open questions each hold one "nothing" line. */
  const val LIVE_REPLY =
    "**Chủ đề cuộc họp:** Hướng dẫn dùng terminal\n" +
      "**Các ý chính:**\n" +
      "*   Mở terminal và chạy lệnh\n" +
      "**Việc cần làm:**\n" +
      "*   Không có việc nào được giao.\n" +
      "**Số liệu:**\n" +
      "*   Không có số liệu nào được nhắc.\n" +
      "**Câu hỏi còn mở:**\n" +
      "*   Không có câu hỏi nào được nêu rõ."
}
