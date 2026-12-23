package io.github.minhhoang2608.devcaption.ui.nav

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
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
import io.github.minhhoang2608.devcaption.domain.LiveSessionController
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.ui.glossary.GlossaryRoute
import io.github.minhhoang2608.devcaption.ui.history.HistoryRoute
import io.github.minhhoang2608.devcaption.ui.history.TranscriptRoute
import io.github.minhhoang2608.devcaption.ui.image.ImageRoute
import io.github.minhhoang2608.devcaption.ui.keys.KeyGate
import io.github.minhhoang2608.devcaption.ui.live.LiveRoute
import io.github.minhhoang2608.devcaption.ui.live.LiveTimerChip
import io.github.minhhoang2608.devcaption.ui.live.LiveUiState
import io.github.minhhoang2608.devcaption.ui.settings.SettingsRoute
import io.github.minhhoang2608.devcaption.ui.settings.UsageStatsRoute
import io.github.minhhoang2608.devcaption.ui.theme.devCaptionBackground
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
  liveSessionController: LiveSessionController =
    (LocalContext.current.applicationContext as DevCaptionApp).container.liveSessionController,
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
  val topBarChips = remember { mutableStateMapOf<String, String>() }
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: TopLevelTab.Translate.route
  val onStats = currentRoute == STATS_ROUTE
  val onSettings = currentRoute == SETTINGS_ROUTE || onStats
  val currentTab =
    TopLevelTab.entries.firstOrNull { it.route == currentRoute } ?: TopLevelTab.Translate

  val onImage = currentRoute == IMAGE_ROUTE
  val onHistory = currentRoute == HISTORY_ROUTE || currentRoute == TRANSCRIPT_ROUTE
  val openSettings = { navController.navigate(SETTINGS_ROUTE) { launchSingleTop = true } }
  Scaffold(
    modifier = Modifier.devCaptionBackground().semantics { testTagsAsResourceId = true },
    containerColor = Color.Transparent,
    topBar = {
      if (!onHistory)
        TopAppBar(
          title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                stringResource(
                  when {
                    onImage -> R.string.image_title
                    onStats -> R.string.stats_title
                    onSettings -> R.string.action_settings
                    else -> currentTab.label
                  }
                )
              )
              if (currentRoute == TopLevelTab.Translate.route) {
                topBarChips[currentRoute]?.let {
                  Spacer(Modifier.width(8.dp))
                  TopBarChip(it, "top_chip_translate")
                }
              }
              if (currentRoute == TopLevelTab.Glossary.route) {
                topBarChips[currentRoute]?.let {
                  Spacer(Modifier.width(8.dp))
                  TopBarChip(it, "top_chip_glossary")
                }
              }
              if (currentRoute == TopLevelTab.Live.route) {
                val listen by liveSessionController.state.collectAsState()
                val elapsed by liveSessionController.elapsedSeconds.collectAsState()
                Spacer(Modifier.width(8.dp))
                LiveTimerChip(LiveUiState(listen = listen, elapsedSeconds = elapsed).timerLabel)
              }
            }
          },
          navigationIcon = {
            if (onSettings || onImage) {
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
            if (currentRoute == TopLevelTab.Live.route) {
              val listen by liveSessionController.state.collectAsState()
              val captions by liveSessionController.captions.collectAsState()
              if (LiveUiState(listen = listen, captions = captions).showNewSession) {
                IconButton(
                  onClick = liveSessionController::newSession,
                  modifier = Modifier.testTag("action_new_session"),
                ) {
                  Icon(
                    painterResource(R.drawable.ic_add),
                    stringResource(R.string.live_new_session),
                  )
                }
              }
            }
            if (!onSettings && !onImage) {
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
      if (!onHistory && !onSettings && !onImage)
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
      composable(TopLevelTab.Translate.route) { entry ->
        KeyGate(setOf(KeyService.OPENROUTER), keyStore, openSettings) {
          val handle = entry.savedStateHandle
          val pickRequested by handle.getStateFlow(PICK_IMAGE_KEY, false).collectAsState()
          TranslateRoute(
            onOpenSettings = openSettings,
            onTopBarChip = { topBarChips[TopLevelTab.Translate.route] = it },
            onOpenImage = { uri -> navController.navigate(imageRoute(uri)) },
            pickImageRequested = pickRequested,
            onPickImageConsumed = { handle[PICK_IMAGE_KEY] = false },
          )
        }
      }
      composable(TopLevelTab.Live.route) {
        KeyGate(setOf(KeyService.OPENROUTER, KeyService.DEEPGRAM), keyStore, openSettings) {
          LiveRoute(onOpenSettings = openSettings)
        }
      }
      composable(TopLevelTab.Glossary.route) {
        GlossaryRoute(onTopBarChip = { topBarChips[TopLevelTab.Glossary.route] = it })
      }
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
        val sessionId = entry.arguments?.getLong("sessionId") ?: return@composable
        TranscriptRoute(sessionId, sessionRepository, onBack = { navController.popBackStack() })
      }
      composable(
        IMAGE_ROUTE,
        arguments = listOf(navArgument("uri") { type = NavType.StringType }),
      ) { entry ->
        val uri = entry.arguments?.getString("uri") ?: return@composable
        ImageRoute(
          uri,
          onClose = { navController.popBackStack() },
          onPickAnother = {
            // The Translate screen (#381) reacts to this flag by opening the picker.
            navController.previousBackStackEntry?.savedStateHandle?.set(PICK_IMAGE_KEY, true)
            navController.popBackStack()
          },
          onOpenSettings = openSettings,
        )
      }
      composable(SETTINGS_ROUTE) {
        settingsContent { navController.navigate(STATS_ROUTE) { launchSingleTop = true } }
      }
      composable(STATS_ROUTE) { statsContent() }
    }
  }
}
