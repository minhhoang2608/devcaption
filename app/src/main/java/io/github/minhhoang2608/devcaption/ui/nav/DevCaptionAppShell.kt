package io.github.minhhoang2608.devcaption.ui.nav

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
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
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveSessionController
import io.github.minhhoang2608.devcaption.domain.ModelListKind
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.domain.SummaryRetry
import io.github.minhhoang2608.devcaption.ui.glossary.GlossaryRoute
import io.github.minhhoang2608.devcaption.ui.history.HistoryRoute
import io.github.minhhoang2608.devcaption.ui.history.TranscriptRoute
import io.github.minhhoang2608.devcaption.ui.image.ImageRoute
import io.github.minhhoang2608.devcaption.ui.image.ImageTopBar
import io.github.minhhoang2608.devcaption.ui.image.ImageTopBarActions
import io.github.minhhoang2608.devcaption.ui.keys.KeyGate
import io.github.minhhoang2608.devcaption.ui.keys.liveKeyRequirement
import io.github.minhhoang2608.devcaption.ui.live.ListeningBar
import io.github.minhhoang2608.devcaption.ui.live.LiveRoute
import io.github.minhhoang2608.devcaption.ui.settings.ModelListRoute
import io.github.minhhoang2608.devcaption.ui.settings.OfflinePackRoute
import io.github.minhhoang2608.devcaption.ui.settings.SettingsRoute
import io.github.minhhoang2608.devcaption.ui.settings.SettingsViewModel
import io.github.minhhoang2608.devcaption.ui.settings.UsageStatsRoute
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.MotionTokens
import io.github.minhhoang2608.devcaption.ui.theme.devCaptionBackground
import io.github.minhhoang2608.devcaption.ui.translate.EngineChip
import io.github.minhhoang2608.devcaption.ui.translate.IncomingTextBus
import io.github.minhhoang2608.devcaption.ui.translate.TranslateEngineSheetHost
import io.github.minhhoang2608.devcaption.ui.translate.TranslateRoute
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DevCaptionAppShell(
  historyRepository: HistoryRepository =
    (LocalContext.current.applicationContext as DevCaptionApp).container.historyRepository,
  sessionRepository: SessionRepository =
    (LocalContext.current.applicationContext as DevCaptionApp).container.sessionRepository,
  summaryRetry: SummaryRetry =
    (LocalContext.current.applicationContext as DevCaptionApp).container.summaryRetry,
  keyStore: KeyStore =
    (LocalContext.current.applicationContext as DevCaptionApp).container.keyStore,
  liveSessionController: LiveSessionController =
    (LocalContext.current.applicationContext as DevCaptionApp).container.liveSessionController,
  settingsContent: @Composable (onOpen: (SettingsSubScreen) -> Unit) -> Unit = {
    SettingsRoute(it)
  },
  statsContent: @Composable () -> Unit = { UsageStatsRoute() },
  /** Top-bar window insets; an injection point for tests (Robolectric reports zero insets). */
  windowInsets: WindowInsets = TopAppBarDefaults.windowInsets,
  incomingTextBus: IncomingTextBus =
    (LocalContext.current.applicationContext as DevCaptionApp).container.incomingTextBus,
) {
  val navController = rememberNavController()
  // The ⋮ button is in the shell's top bar, its sheet on the Glossary screen.
  var glossaryCsvOpen by rememberSaveable { mutableStateOf(false) }
  LaunchedEffect(incomingTextBus, navController) {
    incomingTextBus.switchToTranslate.collect {
      glossaryCsvOpen = false
      // Saved items from Lịch sử never reach this stream: that screen switches the tab itself.
      // Opening Dịch again from Dịch would replace its back stack entry and stop the screen's
      // updates.
      if (navController.currentDestination?.route == TopLevelTab.Translate.route) return@collect
      // Translate is the start destination: pop everything above it (other tab, History, Settings).
      if (!navController.popBackStack(TopLevelTab.Translate.route, inclusive = false)) {
        navController.navigate(TopLevelTab.Translate.route) { launchSingleTop = true }
      }
    }
  }
  val paddings = remember { ShellPaddings() }
  val topBarChips = remember { mutableStateMapOf<String, String>() }
  // Taps on the source chip; the sheet sits outside the key gate, so none is dropped.
  val engineSheetRequests = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
  // By back stack entry: the old image screen is still leaving when the next one opens.
  val imageBars = remember { mutableStateMapOf<String, ImageTopBar>() }
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: TopLevelTab.Translate.route
  val settingsSubScreen = SettingsSubScreen.of(currentRoute)
  val currentTab =
    TopLevelTab.entries.firstOrNull { it.route == currentRoute } ?: TopLevelTab.Translate

  val onImage = currentRoute == IMAGE_ROUTE
  val listenState by liveSessionController.state.collectAsState()
  val listening = listenState != ListenState.Idle
  val chrome = shellChrome(currentRoute, listening)
  // Where a minimised session goes back to.
  var tabBeforeLive by rememberSaveable { mutableStateOf(TopLevelTab.Translate) }
  LaunchedEffect(backStackEntry) {
    val route = backStackEntry?.destination?.route
    TopLevelTab.entries
      .firstOrNull { it.route == route && it != TopLevelTab.Live }
      ?.let { tabBeforeLive = it }
  }
  val minimise = { navController.switchTab(tabBeforeLive) }
  val onTab = chrome.isTab
  val openSettings = { navController.navigate(SETTINGS_ROUTE) { launchSingleTop = true } }
  Scaffold(
    modifier = Modifier.devCaptionBackground().semantics { testTagsAsResourceId = true },
    containerColor = Color.Transparent,
    topBar = {
      if (chrome.showShellTopBar)
        TopAppBar(
          modifier = Modifier.testTag("top_bar"),
          windowInsets = windowInsets,
          colors = shellTopBarColors(),
          title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                stringResource(
                  when {
                    onImage -> R.string.image_title
                    settingsSubScreen != null -> settingsSubScreen.title
                    currentRoute == SETTINGS_ROUTE -> R.string.action_settings
                    else -> currentTab.label
                  }
                ),
                fontSize = if (onTab) 26.sp else 20.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("top_bar_title"),
              )
            }
          },
          navigationIcon = {
            if (chrome.showBack) {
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
            if (currentRoute == TopLevelTab.Translate.route) {
              topBarChips[currentRoute]?.let {
                EngineChip(it, onClick = { engineSheetRequests.tryEmit(Unit) })
              }
            }
            if (onImage) imageBars[backStackEntry?.id]?.let { ImageTopBarActions(it) }
            if (currentRoute == TopLevelTab.Glossary.route) {
              IconButton(
                onClick = { glossaryCsvOpen = true },
                modifier = Modifier.testTag("action_glossary_csv"),
              ) {
                Icon(
                  painterResource(R.drawable.ic_more_vert),
                  stringResource(R.string.action_glossary_csv),
                )
              }
            }
            if (onTab) {
              IconButton(onClick = openSettings, modifier = Modifier.testTag("action_settings")) {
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
      if (chrome.showTabBar)
        Column(Modifier.testTag("bottom_bars")) {
          if (listening)
            RunningSessionBar(liveSessionController) { navController.switchTab(TopLevelTab.Live) }
          FloatingTabBar(selected = currentTab, onSelect = { navController.switchTab(it) })
        }
    },
  ) { padding ->
    paddings.update(chrome, padding, LocalLayoutDirection.current)
    val motion = LocalMotion.current
    val slidePx = with(LocalDensity.current) { MotionTokens.SubScreenSlide.roundToPx() }
    fun AnimatedContentTransitionScope<NavBackStackEntry>.move(pop: Boolean) =
      navMove(initialState.destination.route, targetState.destination.route, pop)
    NavHost(
      navController = navController,
      startDestination = TopLevelTab.Translate.route,
      modifier = Modifier.fillMaxSize(),
      enterTransition = { navEnter(move(pop = false), motion, slidePx) },
      exitTransition = { navExit(move(pop = false), motion, slidePx) },
      popEnterTransition = { navEnter(move(pop = true), motion, slidePx) },
      popExitTransition = { navExit(move(pop = true), motion, slidePx) },
    ) {
      composable(TopLevelTab.Translate.route) { entry ->
        ShellPage(TopLevelTab.Translate.route, paddings) {
          TranslateEngineSheetHost(
            engineSheetRequests,
            onChipLabel = {
              // Only refresh a chip that is shown: a new user without a key sees none.
              if (TopLevelTab.Translate.route in topBarChips)
                topBarChips[TopLevelTab.Translate.route] = it
            },
          )
          KeyGate(setOf(KeyService.OPENROUTER), keyStore) {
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
      }
      composable(TopLevelTab.Live.route) {
        ShellPage(TopLevelTab.Live.route, paddings, listening) {
          // Without an OpenRouter key the captions are translated offline.
          val settingsFlow =
            (LocalContext.current.applicationContext as DevCaptionApp)
              .container
              .settingsRepository
              .settings
          val source by
            remember(settingsFlow) { settingsFlow.map { it.speechSource } }.collectAsState(null)
          // Nothing until the settings load, as the gate does while loading.
          source?.let { speechSource ->
            val need = liveKeyRequirement(speechSource)
            KeyGate(need.required, keyStore, anyOf = need.anyOf) {
              LiveRoute(
                onOpenSettings = openSettings,
                onOpenSession = { navController.navigate(transcriptRoute(it)) },
                onMinimise = minimise,
              )
            }
          }
        }
      }
      composable(TopLevelTab.Glossary.route) {
        ShellPage(TopLevelTab.Glossary.route, paddings) {
          GlossaryRoute(
            csvSheetOpen = glossaryCsvOpen,
            onCsvSheetDismiss = { glossaryCsvOpen = false },
          )
        }
      }
      composable(TopLevelTab.History.route) { entry ->
        ShellPage(TopLevelTab.History.route, paddings) {
          val handle = entry.savedStateHandle
          val deletedRequest by
            handle.getStateFlow<Long?>(DELETED_SESSION_KEY, null).collectAsState()
          HistoryRoute(
            historyRepository,
            sessionRepository,
            onOpenItem = {
              incomingTextBus.publishSaved(it)
              navController.switchTab(TopLevelTab.Translate)
            },
            onOpenSession = { navController.navigate(transcriptRoute(it)) },
            onTryTranslate = { navController.switchTab(TopLevelTab.Translate) },
            onStartListening = { navController.switchTab(TopLevelTab.Live) },
            deletedSessionRequest = deletedRequest,
            onDeletedSessionConsumed = { handle[DELETED_SESSION_KEY] = null },
          )
        }
      }
      composable(
        TRANSCRIPT_ROUTE,
        arguments = listOf(navArgument("sessionId") { type = NavType.LongType }),
      ) { entry ->
        val sessionId = entry.arguments?.getLong("sessionId") ?: return@composable
        ShellPage(TRANSCRIPT_ROUTE, paddings) {
          TranscriptRoute(
            sessionId,
            sessionRepository,
            summaryRetry,
            onBack = { navController.popBackStack() },
            onDeleted = { id ->
              // Lịch sử hides the session and shows the undo bar (#730).
              navController.popBackStack()
              if (navController.currentDestination?.route != TopLevelTab.History.route) {
                navController.switchTab(TopLevelTab.History)
              }
              navController
                .getBackStackEntry(TopLevelTab.History.route)
                .savedStateHandle[DELETED_SESSION_KEY] = id
            },
          )
        }
      }
      composable(
        IMAGE_ROUTE,
        arguments = listOf(navArgument("uri") { type = NavType.StringType }),
      ) { entry ->
        val uri = entry.arguments?.getString("uri") ?: return@composable
        ShellPage(IMAGE_ROUTE, paddings) {
          ImageRoute(
            uri,
            onClose = { navController.popBackStack() },
            onPickAnother = {
              // The Translate screen (#381) reacts to this flag by opening the picker.
              navController.previousBackStackEntry?.savedStateHandle?.set(PICK_IMAGE_KEY, true)
              navController.popBackStack()
            },
            onOpenSettings = openSettings,
            onTopBar = { bar ->
              if (bar == null) imageBars.remove(entry.id) else imageBars[entry.id] = bar
            },
          )
        }
      }
      composable(SETTINGS_ROUTE) {
        ShellPage(SETTINGS_ROUTE, paddings) {
          settingsContent { navController.navigate(it.route) { launchSingleTop = true } }
        }
      }
      composable(STATS_ROUTE) { ShellPage(STATS_ROUTE, paddings) { statsContent() } }
      composable(SettingsSubScreen.Models.route) { entry ->
        ShellPage(SettingsSubScreen.Models.route, paddings) {
          ModelListRoute(rememberSettingsViewModel(entry, navController), ModelListKind.TRANSLATE)
        }
      }
      composable(SettingsSubScreen.VisionModels.route) { entry ->
        ShellPage(SettingsSubScreen.VisionModels.route, paddings) {
          ModelListRoute(rememberSettingsViewModel(entry, navController), ModelListKind.VISION)
        }
      }
      composable(SettingsSubScreen.OfflinePack.route) { entry ->
        ShellPage(SettingsSubScreen.OfflinePack.route, paddings) {
          OfflinePackRoute(rememberSettingsViewModel(entry, navController))
        }
      }
    }
    // Placed after NavHost, with the same lifecycle: it stays in front of NavHost's own handler,
    // also when the app comes back from the background.
    BackHandler(listening && currentRoute == TopLevelTab.Live.route, minimise)
  }
}

/** Reads the timer in its own scope, so a new second does not recompose the shell. */
@Composable
private fun RunningSessionBar(controller: LiveSessionController, onOpen: () -> Unit) {
  val elapsed by controller.elapsedSeconds.collectAsStateWithLifecycle()
  val state by controller.state.collectAsStateWithLifecycle()
  ListeningBar(elapsed, onOpen, paused = state == ListenState.Paused)
}

/** The view model of the Cài đặt screen below [entry], so a sub-screen shows the same state. */
@Composable
private fun rememberSettingsViewModel(
  entry: NavBackStackEntry,
  navController: NavController,
): SettingsViewModel =
  remember(entry) {
    ViewModelProvider(navController.getBackStackEntry(SETTINGS_ROUTE), SettingsViewModel.Factory)[
      SettingsViewModel::class.java]
  }

/**
 * The shell bar is see-through: the app gradient behind the Scaffold shows up to the status bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun shellTopBarColors() =
  TopAppBarDefaults.topAppBarColors(
    containerColor = Color.Transparent,
    scrolledContainerColor = Color.Transparent,
  )
