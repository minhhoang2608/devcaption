package io.github.minhhoang2608.devcaption.ui.translate

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IncomingIntentParserTest {
  private fun send(text: CharSequence?, type: String? = "text/plain") =
    parseIncoming(Intent.ACTION_SEND, type, text, null, false)

  @Test
  fun sendTextPlainAutoTranslates() {
    assertEquals(
      IncomingRequest("The build is flaky on CI.", true),
      send("The build is flaky on CI."),
    )
  }

  @Test
  fun missingEmptyOrBlankTextIsIgnored() {
    assertNull(send(null))
    assertNull(send(""))
    assertNull(send("   "))
  }

  @Test
  fun otherTypesAndActionsAreIgnored() {
    assertNull(send("x", "image/png"))
    assertNull(parseIncoming(Intent.ACTION_MAIN, null, null, null, false))
  }

  @Test
  fun internalExtrasStillWork() {
    assertEquals(IncomingRequest("hi", false), parseIncoming(null, null, null, "hi", false))
    assertEquals(IncomingRequest("hi", true), parseIncoming(null, null, null, "hi", true))
    assertNull(parseIncoming(null, null, null, " ", true))
  }

  @Test
  fun textIsKeptByteForByte() {
    val text = "  Run `./gradlew build` at https://x.dev/a?b=1\n\tError: E0425  "
    assertEquals(text, send(text)?.text)
  }
}
