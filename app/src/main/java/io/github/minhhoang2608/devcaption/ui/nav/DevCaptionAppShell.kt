package io.github.minhhoang2608.devcaption.ui.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.HistoryRepository
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStore
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.ui.glossary.GlossaryRoute
import io.github.minhhoang2608.devcaption.ui.history.HistoryRoute
import io.github.minhhoang2608.devcaption.ui.keys.KeyGate
import io.github.minhhoang2608.devcaption.ui.live.LiveScreen
import io.github.minhhoang2608.devcaption.ui.settings.SettingsRoute
import io.github.minhhoang2608.devcaption.ui.settings.UsageStatsRoute
import io.github.minhhoang2608.devcaption.ui.translate.IncomingTextBus
import io.github.minhhoang2608.devcaption.ui.translate.TranslateRoute
import kotlinx.coroutines.flow.filterNotNull

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevCaptionAppShell(
  historyRepository: HistoryRepository =
    (LocalContext.current.applicationContext as DevCaptionApp).container.historyRepository,
  sessionRepository: SessionRepository =
    (LocalContext.current.applicationContext as DevCaptionApp).container.sessionRepository,
  keyStore: KeyStore =
    (LocalContext.current.applicationContext as DevCaptionApp).container.keyStore,
  settingsContent: @Composable (onOpenStats: () -> Unit) -> Unit = { SettingsRoute(it) },
  statsContent: @Composable () -> Unit = { UsageStatsRoute() },
  incomingTextBus: IncomingTextBus =
    (LocalContext.current.applicationContext as DevCaptionApp).container.incomingTextBus,
) {
  val navController = rememberNavController()
  LaunchedEffect(incomingTextBus, navController) {
    incomingTextBus.pending.filterNotNull().collect {
      // Translate is the start destination: pop everything above it (other tab, History, Settings).
      if (!navController.popBackStack(TopLevelTab.Translate.route, inclusive = false)) {
        navController.navigate(TopLevelTab.Translate.route) { launchSingleTop = true }
      }
    }
  }
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: TopLevelTab.Translate.route
  val onStats = currentRoute == STATS_ROUTE
  val onSettings = currentRoute == SETTINGS_ROUTE || onStats
  val currentTab =
    TopLevelTab.entries.firstOrNull { it.route == currentRoute } ?: TopLevelTab.Translate

  val onHistory = currentRoute == HISTORY_ROUTE || currentRoute == TRANSCRIPT_ROUTE
  val openSettings = { navController.navigate(SETTINGS_ROUTE) { launchSingleTop = true } }
  Scaffold(
    modifier = Modifier.semantics { testTagsAsResourceId = true },
    topBar = {
      if (!onHistory)
        TopAppBar(
          title = {
            Text(
              stringResource(
                when {
                  onStats -> R.string.stats_title
                  onSettings -> R.string.action_settings
                  else -> currentTab.label
                }
              )
            )
          },
          navigationIcon = {
            if (onSettings) {
              IconButton(
                onClick = { navController.popBackStack() },
                modifier = Modifier.testTag("action_back"),
              ) {
                Icon(
                  painterResource(R.drawable.ic_arrow_back),
                  stringResource(R.string.action_back),
                )
              }
            }
          },
          actions = {
            if (!onSettings) {
              IconButton(
                onClick = { navController.navigate(HISTORY_ROUTE) { launchSingleTop = true } },
                modifier = Modifier.testTag("action_history"),
              ) {
                Icon(
                  painterResource(R.drawable.ic_history),
                  stringResource(R.string.action_history),
                )
              }
              IconButton(
                onClick = { navController.navigate(SETTINGS_ROUTE) { launchSingleTop = true } },
                modifier = Modifier.testTag("action_settings"),
              ) {
                Icon(
                  painterResource(R.drawable.ic_settings),
                  stringResource(R.string.action_settings),
                )
              }
            }
          },
        )
    },
    bottomBar = {
      if (!onHistory && !onSettings)
        NavigationBar {
          TopLevelTab.entries.forEach { tab ->
            NavigationBarItem(
              selected = tab == currentTab,
              onClick = {
                navController.navigate(tab.route) {
                  popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                  launchSingleTop = true
                  restoreState = true
                }
              },
              icon = { Icon(painterResource(tab.icon), contentDescription = null) },
              label = { Text(stringResource(tab.label)) },
              modifier = Modifier.testTag(tab.testTag),
            )
          }
        }
    },
  ) { padding ->
    NavHost(
      navController = navController,
      startDestination = TopLevelTab.Translate.route,
      modifier = Modifier.padding(if (onHistory) PaddingValues() else padding),
    ) {
      composable(TopLevelTab.Translate.route) {
        KeyGate(setOf(KeyService.OPENROUTER), keyStore, openSettings) {
          TranslateRoute(onOpenSettings = openSettings)
        }
      }
      composable(TopLevelTab.Live.route) {
        KeyGate(setOf(KeyService.OPENROUTER, KeyService.DEEPGRAM), keyStore, openSettings) {
          LiveScreen()
        }
      }
      composable(TopLevelTab.Glossary.route) { GlossaryRoute() }
      composable(HISTORY_ROUTE) {
        HistoryRoute(
          historyRepository,
          sessionRepository,
          onOpenSession = { navController.navigate(transcriptRoute(it)) },
          onBack = { navController.popBackStack() },
        )
      }
      composable(
        TRANSCRIPT_ROUTE,
        arguments = listOf(navArgument("sessionId") { type = NavType.LongType }),
      ) { entry ->
        val sessionId = entry.arguments?.getLong("sessionId")
        Box(
          Modifier.fillMaxSize().testTag("screen_transcript").semantics {
            contentDescription = "session:$sessionId"
          }
        )
      }
      composable(SETTINGS_ROUTE) {
        settingsContent { navController.navigate(STATS_ROUTE) { launchSingleTop = true } }
      }
      composable(STATS_ROUTE) { statsContent() }
    }
  }
}
