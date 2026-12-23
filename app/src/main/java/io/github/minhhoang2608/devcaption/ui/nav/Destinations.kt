package io.github.minhhoang2608.devcaption.ui.nav

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import io.github.minhhoang2608.devcaption.R

const val IMAGE_ROUTE = "image?uri={uri}"

fun imageRoute(uri: String) =
  "image?uri=" + java.net.URLEncoder.encode(uri, "UTF-8").replace("+", "%20")

/** SavedStateHandle flag set on the previous screen when the user taps "Ảnh khác". */
const val PICK_IMAGE_KEY = "pick_image"

const val TRANSCRIPT_ROUTE = "transcript/{sessionId}"

fun transcriptRoute(sessionId: Long) = "transcript/$sessionId"

enum class TopLevelTab(
  val route: String,
  @StringRes val label: Int,
  @DrawableRes val icon: Int,
  val testTag: String,
) {
  Translate("translate", R.string.tab_translate, R.drawable.ic_tab_translate, "tab_translate"),
  Live("live", R.string.tab_live, R.drawable.ic_tab_live, "tab_live"),
  History("history", R.string.tab_history, R.drawable.ic_tab_history, "tab_history"),
  Glossary("glossary", R.string.tab_glossary, R.drawable.ic_tab_glossary, "tab_glossary"),
}

const val SETTINGS_ROUTE = "settings"
const val STATS_ROUTE = "settings/stats"

/** The screens that open from a row of Cài đặt. */
enum class SettingsSubScreen(val route: String, @StringRes val title: Int) {
  Models("settings/models", R.string.pref_models_title),
  OfflinePack("settings/offline-pack", R.string.pack_section_title),
  VisionModels("settings/vision-models", R.string.pref_vision_models_title),
  Stats(STATS_ROUTE, R.string.stats_title);

  companion object {
    fun of(route: String?) = entries.firstOrNull { it.route == route }
  }
}

/** What the app shell draws around a destination. One place for the tab bar / back rules. */
data class ShellChrome(
  val showTabBar: Boolean,
  val showBack: Boolean,
  val showShellTopBar: Boolean,
  val isTab: Boolean,
)

/**
 * Tab routes (and unknown/null, treated as Translate) show the tab bar; sub-screens hide it. While
 * a session runs ([listening]), Trực tiếp has its own top row and control bar instead of the
 * shell's.
 */
fun shellChrome(route: String?, listening: Boolean = false): ShellChrome =
  when {
    listening && route == TopLevelTab.Live.route ->
      ShellChrome(showTabBar = false, showBack = false, showShellTopBar = false, isTab = true)
    else -> shellChromeOf(route)
  }

private fun shellChromeOf(route: String?): ShellChrome =
  when (route) {
    SETTINGS_ROUTE,
    STATS_ROUTE,
    IMAGE_ROUTE ->
/** Tab routes (and unknown/null, treated as Translate) show the tab bar; sub-screens hide it. */
fun shellChrome(route: String?): ShellChrome =
  when {
    route == SETTINGS_ROUTE || route == IMAGE_ROUTE || SettingsSubScreen.of(route) != null ->
      ShellChrome(showTabBar = false, showBack = true, showShellTopBar = true, isTab = false)
    route == TRANSCRIPT_ROUTE ->
      ShellChrome(showTabBar = false, showBack = false, showShellTopBar = false, isTab = false)
    else -> ShellChrome(showTabBar = true, showBack = false, showShellTopBar = true, isTab = true)
  }

fun NavController.switchTab(tab: TopLevelTab) {
  navigate(tab.route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
  }
}
