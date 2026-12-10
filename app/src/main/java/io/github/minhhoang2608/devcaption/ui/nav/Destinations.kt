package io.github.minhhoang2608.devcaption.ui.nav

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.github.minhhoang2608.devcaption.R

const val HISTORY_ROUTE = "history"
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
  Glossary("glossary", R.string.tab_glossary, R.drawable.ic_tab_glossary, "tab_glossary"),
}

const val SETTINGS_ROUTE = "settings"
const val STATS_ROUTE = "settings/stats"
