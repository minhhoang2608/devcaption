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

  private val keep = "**Các ý chính:**\n* Mở terminal"

  @Test
  fun emptyGroupsInAllHeadingForms() {
    val figures = "• Không có số liệu, ngày tháng được nhắc đến trong bản ghi (chỉ提到 các phiên bản)"
    val question = "Không có câu hỏi nào được nêu rõ trong bản ghi."
    val forms =
      listOf(
        "**Số liệu:**\n$figures",
        "**Số liệu**:\n$figures",
        "* **Số liệu:**\n$figures",
        "### Số liệu\n$figures",
        "Số liệu, ngày tháng, tên người, phiên bản:\n$figures",
        "**Câu hỏi còn mở:** $question",
        "**Câu hỏi còn mở**: $question",
        "* **Câu hỏi còn mở:** $question",
        "Câu hỏi còn mở: $question",
      )
    for (f in forms) {
      val text = "$f\n$keep"
      val out = SummaryEmptyGroups.drop(text)
      assertEquals(keep, out, f)
      assertEquals(out, SummaryEmptyGroups.drop(out))
    }
  }

  @Test
  fun otherPhrasingsAndWrappedLinesAreDropped() {
    for (body in
      listOf(
        "Chưa có quyết định nào.",
        "Không câu hỏi nào được đề cập trong bản ghi.",
        "Không có câu hỏi nào được nêu rõ\ntrong bản ghi.",
      )) {
      assertEquals(keep, SummaryEmptyGroups.drop("**Câu hỏi còn mở:**\n$body\n$keep"), body)
    }
  }

  @Test
  fun groupWithARealItemKeepsEverything() {
    val text = "**Số liệu:**\n• Không có số liệu nào được nhắc\n• Claude Opus 4\n$keep"
    assertEquals(text, SummaryEmptyGroups.drop(text))
  }

  @Test
  fun khongCoInsideContentGroupsIsKept() {
    val a = "**Các ý chính:**\n* Không có backup nên phải rollback"
    assertEquals(a, SummaryEmptyGroups.drop(a))
    val b = "**Việc cần làm:**\n* Không có backup nên phải rollback\n$keep"
    assertEquals(b, SummaryEmptyGroups.drop(b))
    val c = "**Các ý chính:**\nCâu hỏi: tại sao lỗi xảy ra"
    assertEquals(c, SummaryEmptyGroups.drop(c))
  }

  private val emptyQ = "Không có câu hỏi nào được nêu rõ trong bản ghi."

  @Test
  fun `open questions group is dropped in every heading and item layout`() {
    val headings =
      listOf(
        "## Câu hỏi còn mở",
        "### 4. Câu hỏi còn mở",
        "**Câu hỏi còn mở**",
        "**Câu hỏi còn mở:**",
        "**4. Câu hỏi còn mở**",
        "4. Câu hỏi còn mở",
        "4) Câu hỏi còn mở:",
        "- Câu hỏi còn mở",
        "- **Câu hỏi còn mở**",
        "Câu hỏi còn mở",
        "Câu hỏi còn mở:",
      )
    val items = listOf(emptyQ, "- $emptyQ", "* $emptyQ", "1. $emptyQ", "**$emptyQ**", "*$emptyQ*")
    for (h in headings) for (item in items) {
      val last = "**Các ý chính:**\n* Mở terminal\n$h\n$item"
      assertEquals("**Các ý chính:**\n* Mở terminal", SummaryEmptyGroups.drop(last), "$h | $item")
      val middle = "**Các ý chính:**\n* Mở terminal\n$h\n$item\n**Việc cần làm:**\n* Deploy"
      assertEquals(
        "**Các ý chính:**\n* Mở terminal\n**Việc cần làm:**\n* Deploy",
        SummaryEmptyGroups.drop(middle),
        "$h | $item",
      )
    }
  }

  @Test
  fun `a bare heading sentence and real groups survive`() {
    val a = "**Các ý chính:**\nCâu hỏi còn mở về ngân sách là ai trả."
    assertEquals(a, SummaryEmptyGroups.drop(a))
    val b = "**Câu hỏi còn mở:**\n$emptyQ\n* Ai trả tiền?"
    assertEquals(b, SummaryEmptyGroups.drop(b))
    val c = "**Số liệu:**\n* Không có downtime khi deploy"
    assertEquals(c, SummaryEmptyGroups.drop(c))
  }

  @Test
  fun `every group is dropped in numbered, bare and bold layouts, last and middle`() {
    val empties =
      mapOf(
        "Số liệu" to "Không có số liệu nào được nêu rõ trong bản ghi.",
        "Quyết định" to "Không có quyết định nào được nêu rõ trong bản ghi.",
        "Việc cần làm" to "Không có việc cần làm nào được nêu rõ trong bản ghi.",
        "Câu hỏi còn mở" to emptyQ,
      )
    for ((name, empty) in empties) {
      val headings = listOf("2. $name", "$name:", "**$name**", "**2. $name:**", "- $name")
      for (h in headings) for (item in listOf(empty, "- $empty", "**$empty**")) {
        val last = "**Các ý chính:**\n* Mở terminal\n$h\n$item"
        assertEquals("**Các ý chính:**\n* Mở terminal", SummaryEmptyGroups.drop(last), "$h | $item")
        val middle = "**Các ý chính:**\n* Mở terminal\n$h\n$item\n**Chủ đề:**\n* Deploy"
        assertEquals(
          "**Các ý chính:**\n* Mở terminal\n**Chủ đề:**\n* Deploy",
          SummaryEmptyGroups.drop(middle),
          "$h | $item",
        )
      }
    }
  }

  @Test
  fun `the owner wording with nêu bật is dropped`() {
    val empty = "Không có câu hỏi nào được nêu bật trong bản ghi."
    val text = "**Các ý chính:**\n* A\nCâu hỏi còn mở\n$empty"
    assertEquals("**Các ý chính:**\n* A", SummaryEmptyGroups.drop(text))
    val numbered = "**Các ý chính:**\n* A\n4. Câu hỏi còn mở\n$empty"
    assertEquals("**Các ý chính:**\n* A", SummaryEmptyGroups.drop(numbered))
  }

  @Test
  fun `a numbered group with the empty sentence and a real item is kept in full`() {
    val text = "**Các ý chính:**\n* A\n4. Câu hỏi còn mở\n$emptyQ\n* Ai trả tiền?"
    assertEquals(text, SummaryEmptyGroups.drop(text))
  }
}
