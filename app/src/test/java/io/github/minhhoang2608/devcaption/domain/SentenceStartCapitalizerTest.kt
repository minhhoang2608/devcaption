package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class SentenceStartCapitalizerTest {
  private fun e(term: String, keep: Boolean = true) =
    GlossaryEntry(term = term, translation = term, keepEnglish = keep)

  private val glossary =
    listOf(e("logs"), e("pull request"), e("pods"), e("deploy"), e("iOS"), e("gRPC"))

  private fun cap(text: String) = SentenceStartCapitalizer.apply(text, glossary)

  @Test
  fun startOfText() {
    assertEquals("Logs cho thấy pod bị restart.", cap("logs cho thấy pod bị restart."))
    assertEquals("Pull request đã merge.", cap("pull request đã merge."))
  }

  @Test
  fun afterSentenceEndAndLineBreaks() {
    assertEquals(
      "Build lỗi. Logs cho thấy timeout! Pods vẫn chạy? Deploy lại…",
      cap("Build lỗi. logs cho thấy timeout! pods vẫn chạy? deploy lại…"),
    )
    assertEquals("Lỗi rồi.\nLogs đây\r\nPods kia", cap("Lỗi rồi.\nlogs đây\r\npods kia"))
    assertEquals("  Logs có lỗi", cap("  logs có lỗi"))
  }

  @Test
  fun listMarkersAtLineStart() {
    assertEquals(
      "- Logs lỗi\n* Pods chạy\n• Deploy xong",
      cap("- logs lỗi\n* pods chạy\n• deploy xong"),
    )
  }

  @Test
  fun middleOfSentenceUnchanged() {
    val text = "Kiểm tra logs và pods trước khi deploy."
    assertEquals(text, cap(text))
    assertEquals("Xem file.logs ngay", cap("Xem file.logs ngay"))
    assertEquals("a - logs", cap("a - logs"))
  }

  @Test
  fun termsWithOwnCasingAndNonTermsUnchanged() {
    assertEquals("iOS bị crash. gRPC timeout.", cap("iOS bị crash. gRPC timeout."))
    assertEquals("kubectl get pods. hôm nay ổn.", cap("kubectl get pods. hôm nay ổn."))
  }

  @Test
  fun alreadyCapitalisedUnchanged() {
    assertEquals("Logs cho thấy. LOGS đây.", cap("Logs cho thấy. LOGS đây."))
  }

  @Test
  fun protectedSegmentsNeverChanged() {
    assertEquals("`logs` cho thấy lỗi.", cap("`logs` cho thấy lỗi."))
    val block = "Chạy:\n```\nlogs --tail 10\n```\nLogs ở trên."
    assertEquals(block, cap("Chạy:\n```\nlogs --tail 10\n```\nlogs ở trên."))
    assertEquals("https://x.dev/logs. Logs đây", cap("https://x.dev/logs. logs đây"))
  }

  @Test
  fun emptyInputs() {
    assertEquals("", cap(""))
    assertEquals("logs cho thấy", SentenceStartCapitalizer.apply("logs cho thấy", emptyList()))
  }

  private class Fixed(private val out: String) : TranslateEngine {
    override suspend fun translate(text: String, direction: Direction) =
      TranslateResult(out, TranslationSource.MLKIT)
  }

  @Test
  fun engineCapitalisesEnViOnly() = runTest {
    val engine = SentenceStartTranslateEngine(Fixed("logs cho thấy lỗi.")) { glossary }
    assertEquals("Logs cho thấy lỗi.", engine.translate("x", Direction.EN_VI).text)
    assertEquals(TranslationSource.MLKIT, engine.translate("x", Direction.EN_VI).source)
    assertEquals("logs cho thấy lỗi.", engine.translate("x", Direction.VI_EN).text)
  }

  @Test
  fun engineKeepsResultWhenGlossaryFails() = runTest {
    val engine =
      SentenceStartTranslateEngine(Fixed("logs cho thấy lỗi.")) { throw IllegalStateException() }
    assertEquals("logs cho thấy lỗi.", engine.translate("x", Direction.EN_VI).text)
  }
}
