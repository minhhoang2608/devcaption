package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FoldTest {
  @Test
  fun foldsVietnamese() {
    assertEquals("trien khai", "TRIỂN KHAI".fold())
    assertEquals("dang nhap", "Đăng nhập".fold())
  }

  @Test fun asciiIsOnlyLowerCased() = assertEquals("pull request", "Pull Request".fold())

  @Test
  fun dWithStroke() {
    assertEquals("d", "đ".fold())
    assertEquals("d", "Đ".fold())
  }

  @Test
  fun toneMarks() = {
    val s = "ạảãàáâậầấẩẫăắằặẳẵ"
    assertEquals("a".repeat(s.length), s.fold())
  }

  @Test
  fun horns() {
    assertEquals("u", "ư".fold())
    assertEquals("o", "ơ".fold())
  }

  @Test fun empty() = assertEquals("", "".fold())
}
