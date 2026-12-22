package io.github.minhhoang2608.devcaption.ui.nav

import java.net.URLDecoder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DestinationsTest {
  @Test
  fun imageRouteEncodesContentUri() {
    val uri = "content://media/external/images/media/1 2?x=a&y=b"
    val route = imageRoute(uri)
    assertEquals("image?uri=", route.take("image?uri=".length))
    val arg = route.removePrefix("image?uri=")
    assertEquals(false, arg.contains("/") || arg.contains("&") || arg.contains(" "))
    assertEquals(uri, URLDecoder.decode(arg.replace("%20", "+"), "UTF-8"))
  }
}
