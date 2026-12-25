package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ProtectedSegmentsTest {
  private fun roundTrip(text: String): Masked {
    val masked = ProtectedSegments.mask(text)
    assertEquals(RestoreResult.Ok(text), ProtectedSegments.restore(masked.text, masked.segments))
    return masked
  }

  @Test
  fun inlineCodeIsMasked() {
    val m = roundTrip("The pipeline fails when `npm ci` runs on the staging runner.")
    assertEquals(listOf("`npm ci`"), m.segments)
    assertTrue("⟦0⟧" in m.text)
  }

  @Test
  fun technicalKindsRoundTripAsOwnSegments() {
    val fenced = "  ```kotlin\n  val a = 1\n\n  val b = 2\n  ```"
    val text =
      "$fenced\nSee https://example.com/a?b=1 and app/src/main/AndroidManifest.xml\n" +
        "./gradlew assembleDebug\nCall getUserById() now."
    val m = roundTrip(text)
    assertEquals(
      listOf(
        fenced.trimStart(),
        "https://example.com/a?b=1",
        "app/src/main/AndroidManifest.xml",
        "./gradlew assembleDebug",
        "getUserById()",
      ),
      m.segments,
    )
  }

  @Test
  fun plainWordsAreLeftAlone() {
    for (t in listOf("deploy", "API", "on-call", "deploy the API on-call")) {
      val m = roundTrip(t)
      assertEquals(t, m.text)
      assertTrue(m.segments.isEmpty())
    }
  }

  @Test fun emptyText() = assertEquals(Masked("", emptyList()), ProtectedSegments.mask(""))

  @Test
  fun adjacentSegments() {
    assertEquals(listOf("`a`", "`b`"), roundTrip("`a``b`").segments)
    assertEquals(listOf("foo()", "bar()"), roundTrip("foo()bar()").segments)
    assertEquals(listOf("https://x.io/a"), roundTrip("(https://x.io/a).").segments)
  }

  @Test
  fun existingPlaceholderTextIsKept() {
    val m = ProtectedSegments.mask("odd ⟦0⟧ text with `x`")
    assertEquals(listOf("`x`"), m.segments)
    assertEquals("odd ⟦0⟧ text with ⟦0⟧", m.text)
  }

  @Test
  fun crlfRoundTrip() {
    val m = roundTrip("Run:\r\n$ git status\r\n```\r\nx\r\n```\r\nDone")
    assertEquals(listOf("$ git status", "```\r\nx\r\n```"), m.segments)
  }

  @Test
  fun unterminatedFenceIsNotABlock() {
    val m = roundTrip("```\nno end here")
    assertTrue(m.segments.none { it.startsWith("```") })
  }

  @Test
  fun restoreAcceptsEmptyAndReordered() {
    assertEquals(RestoreResult.Ok("abc"), ProtectedSegments.restore("abc", emptyList()))
    assertEquals(RestoreResult.Ok("y x"), ProtectedSegments.restore("⟦1⟧ ⟦0⟧", listOf("x", "y")))
  }

  @Test
  fun restoreErrors() {
    assertEquals(
      PlaceholderError.UNKNOWN,
      (ProtectedSegments.restore("⟦2⟧", listOf("x")) as RestoreResult.Invalid).error,
    )
    assertEquals(
      PlaceholderError.DUPLICATED,
      (ProtectedSegments.restore("⟦0⟧⟦0⟧", listOf("x")) as RestoreResult.Invalid).error,
    )
    assertEquals(
      PlaceholderError.MISSING,
      (ProtectedSegments.restore("⟦ 0 ⟧", listOf("x")) as RestoreResult.Invalid).error,
    )
  }

  @Test
  fun protectedRangesAgreeWithMaskSegments() {
    val text =
      "Run `npm ci` then open https://example.com/a and see getUserById() in app/Main.kt ok"
    val ranges = ProtectedSegments.protectedRanges(text)
    assertEquals(
      ProtectedSegments.mask(text).segments,
      ranges.map { text.substring(it.first, it.last + 1) },
    )
  }

  @Test
  fun indentedCodeBlockAfterBlankLineIsOneSegment() {
    val code = "def health_check():\n        return {\"status\": \"ok\", \"redis\": ping_redis()}"
    val text = "Open a ticket with the trace ID.\n\n    $code\n"
    val m = roundTrip(text)
    assertEquals("Open a ticket with the trace ID.\n\n    ⟦0⟧\n", m.text)
    assertEquals(listOf(code), m.segments)
  }

  @Test
  fun indentedCodeBlockKeepsInnerBlankLinesAndDropsTrailingOnes() {
    val text = "\tval a = 1\n\n\tval b = 2\n\n\nThen run it."
    val m = roundTrip(text)
    assertEquals("\t⟦0⟧\n\n\nThen run it.", m.text)
    assertEquals(listOf("val a = 1\n\n\tval b = 2"), m.segments)
  }

  @Test
  fun indentedLineRightAfterProseIsNotABlock() {
    val m = roundTrip("Some prose here\n    keeps going as prose\n\n   three spaces only")
    assertEquals(emptyList<String>(), m.segments)
  }

  @Test
  fun partialReplyNeverShowsAnUnfinishedPlaceholder() {
    val segments = listOf("`npm ci`", "`main`")
    assertEquals("Chạy ", ProtectedSegments.restorePartial("Chạy ⟦", segments))
    assertEquals("Chạy ", ProtectedSegments.restorePartial("Chạy ⟦0", segments))
    assertEquals("Chạy `npm ci`", ProtectedSegments.restorePartial("Chạy ⟦0⟧", segments))
    assertEquals(
      "Chạy `npm ci` trên ",
      ProtectedSegments.restorePartial("Chạy ⟦0⟧ trên ⟦1", segments),
    )
    assertEquals(
      "Chạy `npm ci` trên `main`",
      ProtectedSegments.restorePartial("Chạy ⟦0⟧ trên ⟦1⟧", segments),
    )
    // An index the model made up is left out rather than shown.
    assertEquals("Chạy  nhé", ProtectedSegments.restorePartial("Chạy ⟦7⟧ nhé", segments))
  }

  @Test
  fun restoreSummaryAllowsMissingAndRepeatedPlaceholders() {
    val segs = listOf("npm ci", "v1.0.0")
    assertEquals(
      RestoreResult.Ok("v1.0.0 và v1.0.0"),
      ProtectedSegments.restoreSummary("⟦1⟧ và ⟦1⟧", segs),
    )
    assertEquals(RestoreResult.Ok("không có"), ProtectedSegments.restoreSummary("không có", segs))
  }

  @Test
  fun restoreSummaryRejectsUnknownIndex() {
    assertEquals(
      RestoreResult.Invalid(PlaceholderError.UNKNOWN, 5),
      ProtectedSegments.restoreSummary("⟦5⟧", listOf("a")),
    )
  }

  @Test
  fun commandsInsideASentenceAreMaskedWithArguments() {
    val cases =
      mapOf(
        "Run ./gradlew test --info before you push." to listOf("./gradlew test --info"),
        "Run npm run build and then docker compose up -d on the server." to
          listOf("npm run build", "docker compose up -d"),
        "Please run git status and check the output." to listOf("git status"),
        "Then git push origin feat/12-x." to listOf("git push origin feat/12-x"),
        "Try sudo docker ps -a now" to listOf("sudo docker ps -a"),
        "Use curl -s https://x.io/a and wait." to listOf("curl -s https://x.io/a"),
      )
    for ((text, expected) in cases) assertEquals(expected, roundTrip(text).segments, text)
  }

  @Test
  fun flagsAreMaskedOnTheirOwn() {
    assertEquals(listOf("--dry-run"), roundTrip("Add --dry-run").segments)
    assertEquals(listOf("--out=build/x"), roundTrip("use --out=build/x").segments)
    assertEquals(listOf("-v"), roundTrip("pass -v").segments)
    assertEquals(emptyList<String>(), roundTrip("the on-call engineer saw and/or - item").segments)
    assertEquals(listOf("ORA-00942"), roundTrip("ORA-00942").segments)
  }

  @Test
  fun callsWithArgumentsAreMaskedWithBrackets() {
    assertEquals(
      listOf("getUserById(id)", "UserService.kt"),
      roundTrip("Call getUserById(id) in UserService.kt now.").segments,
    )
    assertEquals(listOf("repo.find(a, b)"), roundTrip("Use repo.find(a, b) here").segments)
    assertEquals(emptyList<String>(), roundTrip("Pick the user(s) you want").segments)
    assertEquals(listOf("getUserById()"), roundTrip("Call getUserById() now.").segments)
  }

  @Test
  fun ordinarySentencesStayPlain() {
    listOf(
        "make sure to test it",
        "go to the node",
        "we use docker on the server",
        "git is great",
        "Please push the button",
      )
      .forEach { assertEquals(emptyList<String>(), roundTrip(it).segments, it) }
  }
}
