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

  @Test
  fun shellChrome_tabs_showTabBarNoBack() {
    for (tab in TopLevelTab.entries) {
      val c = shellChrome(tab.route)
      assertEquals(true, c.showTabBar)
      assertEquals(false, c.showBack)
      assertEquals(true, c.showShellTopBar)
    }
    assertEquals(true, shellChrome(null).showTabBar)
  }

  @Test
  fun shellChrome_settingsStatsImage_showBackNoTabBar() {
    for (route in
      listOf(SETTINGS_ROUTE, IMAGE_ROUTE) + SettingsSubScreen.entries.map { it.route }) {
      val c = shellChrome(route)
      assertEquals(false, c.showTabBar)
      assertEquals(true, c.showBack)
      assertEquals(true, c.showShellTopBar)
    }
  }

  @Test
  fun shellChrome_transcript_hidesShellBarAndTabBar() {
    val c = shellChrome(TRANSCRIPT_ROUTE)
    assertEquals(false, c.showTabBar)
    assertEquals(false, c.showShellTopBar)
  }
}
