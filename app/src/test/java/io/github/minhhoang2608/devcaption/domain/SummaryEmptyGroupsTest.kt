package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SummaryEmptyGroupsTest {
  @Test
  fun ownersReplyLosesDecisionsAndTasksGroups() {
    val text =
      "**Chủ đề:** Hướng dẫn\n" +
        "**Quyết định đã chốt:**\n" +
        "Không có quyết định nào được chốt.\n" +
        "**Việc cần làm:** Không có nhóm việc rõ ràng trong bản ghi. Người nói đang hướng dẫn cài đặt.\n" +
        "**Các ý chính:**\n" +
        "* Mở terminal"
    val out = SummaryEmptyGroups.drop(text)
    assertEquals("**Chủ đề:** Hướng dẫn\n**Các ý chính:**\n* Mở terminal", out)
  }

  @Test
  fun phoneReplyLosesOnlyTheOpenQuestions() {
    val out = SummaryEmptyGroups.drop(SummaryFixtures.PHONE_REPLY)
    assertFalse(out.contains("Câu hỏi còn mở"))
    assertTrue(out.contains("**Số liệu:**"))
    assertTrue(out.contains("Ký hiệu định dạng"))
  }

  @Test
  fun liveReplyLosesAllThreeGroups() {
    val out = SummaryEmptyGroups.drop(SummaryFixtures.LIVE_REPLY)
    assertEquals(
      "**Chủ đề cuộc họp:** Hướng dẫn dùng terminal\n**Các ý chính:**\n*   Mở terminal và chạy lệnh",
      out,
    )
  }

  @Test
  fun realContentStartingWithKhongCoSurvives() {
    val withOthers = "**Việc cần làm:**\n* Không có bản backup cho DB production\n* Tạo backup"
    assertEquals(withOthers, SummaryEmptyGroups.drop(withOthers))
    val only = "**Việc cần làm:**\n* Không có bản backup cho DB production"
    assertEquals(only, SummaryEmptyGroups.drop(only))
    val point = "**Các ý chính:**\n* Không có nhóm nào chạy được"
    assertEquals(point, SummaryEmptyGroups.drop(point))
  }

  @Test
  fun idempotentAndUntouchedWithoutGroups() {
    val once = SummaryEmptyGroups.drop(SummaryFixtures.LIVE_REPLY)
    assertEquals(once, SummaryEmptyGroups.drop(once))
    val plain = "Cuộc họp bàn về API\nChốt kế hoạch rollback"
    assertEquals(plain, SummaryEmptyGroups.drop(plain))
  }
}
