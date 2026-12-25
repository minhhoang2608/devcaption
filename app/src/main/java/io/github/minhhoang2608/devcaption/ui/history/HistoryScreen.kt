package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.HistoryDay
import io.github.minhhoang2608.devcaption.domain.HistoryDayGroup
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.domain.HistoryRepository
import io.github.minhhoang2608.devcaption.domain.SessionDeletion
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.domain.groupByDay
import io.github.minhhoang2608.devcaption.ui.components.EmptyState
import io.github.minhhoang2608.devcaption.ui.components.GradientPillButton
import io.github.minhhoang2608.devcaption.ui.components.Segment
import io.github.minhhoang2608.devcaption.ui.components.SegmentedSelector
import io.github.minhhoang2608.devcaption.ui.components.UndoBar
import io.github.minhhoang2608.devcaption.ui.nav.LocalShellBottomInset
import io.github.minhhoang2608.devcaption.ui.nav.plusShellBottom
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.MotionTokens
import io.github.minhhoang2608.devcaption.ui.theme.PillShape
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.StateFlow

@Composable
fun HistoryRoute(
  repository: HistoryRepository,
  sessionRepository: SessionRepository,
  onOpenItem: (HistoryItem) -> Unit,
  onOpenSession: (Long) -> Unit,
  onTryTranslate: () -> Unit,
  onStartListening: () -> Unit,
  deletedSessionRequest: Long? = null,
  onDeletedSessionConsumed: () -> Unit = {},
  clock: Clock = (LocalContext.current.applicationContext as DevCaptionApp).container.clock,
  undoMillis: Long =
    (LocalContext.current.applicationContext as DevCaptionApp).container.historyUndoMillis,
  sessionDeletion: SessionDeletion =
    (LocalContext.current.applicationContext as DevCaptionApp).container.sessionDeletion,
  recordingSessionId: StateFlow<Long?> =
    (LocalContext.current.applicationContext as DevCaptionApp)
      .container
      .sessionRecordingObserver
      .recordingSessionId,
) {
  val vm: HistoryViewModel =
    viewModel(factory = HistoryViewModel.factory(repository, clock, undoMillis))
  val state by vm.state.collectAsStateWithLifecycle()
  val sessionsVm: SessionsViewModel =
    viewModel(
      factory =
        SessionsViewModel.factory(
          sessionRepository,
          clock,
          sessionDeletion,
          recordingSessionId,
          undoMillis,
        )
    )
  val sessionsState by sessionsVm.state.collectAsStateWithLifecycle()
  var tab by rememberSaveable { mutableStateOf(HistoryTab.Translations) }
  // A delete asked on the transcript screen: consume it first, so it runs exactly once.
  LaunchedEffect(deletedSessionRequest) {
    val id = deletedSessionRequest ?: return@LaunchedEffect
    onDeletedSessionConsumed()
    tab = HistoryTab.Sessions
    sessionsVm.onDelete(id)
  }
  HistoryScreen(
    state = state,
    onQueryChange = vm::onQueryChange,
    onFavoritesOnlyChange = vm::onFavoritesOnlyChange,
    onToggleFavorite = vm::onToggleFavorite,
    onOpen = onOpenItem,
    onDelete = vm::onDelete,
    onUndo = vm::onUndo,
    selectedTab = tab,
    onTabChange = { tab = it },
    onTryTranslate = onTryTranslate,
    sessionDeleted = sessionsState.deletedId != null,
    onSessionUndo = sessionsVm::onUndo,
    sessionsContent = {
      SessionList(
        state = sessionsState,
        onQueryChange = sessionsVm::onQueryChange,
        onOpen = onOpenSession,
        onStartListening = onStartListening,
        onDelete = sessionsVm::onDelete,
      )
    },
  )
}

@Composable
fun HistoryScreen(
  state: HistoryUiState,
  onQueryChange: (String) -> Unit,
  onFavoritesOnlyChange: (Boolean) -> Unit,
  onToggleFavorite: (Long, Boolean) -> Unit,
  onOpen: (HistoryItem) -> Unit,
  onDelete: (HistoryItem) -> Unit,
  onUndo: () -> Unit,
  modifier: Modifier = Modifier,
  selectedTab: HistoryTab = HistoryTab.Translations,
  onTabChange: (HistoryTab) -> Unit = {},
  onTryTranslate: () -> Unit = {},
  zone: ZoneId = ZoneId.systemDefault(),
  sessionDeleted: Boolean = false,
  onSessionUndo: () -> Unit = {},
  sessionsContent: @Composable () -> Unit = {},
) {
  Scaffold(
    modifier = modifier.semantics { testTagsAsResourceId = true }.testTag("screen_history"),
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets(0),
    snackbarHost = {
      // One bar at a time: the newer session delete wins over the translation one.
      if (sessionDeleted)
        DeletedMessage(
          true,
          stringResource(R.string.sessions_deleted),
          onSessionUndo,
          "sessions_undo",
          "sessions_undo_bar",
        )
      else
        DeletedMessage(
          state.deleted != null,
          stringResource(R.string.history_deleted),
          onUndo,
          "history_undo",
          "history_undo_bar",
        )
    },
  ) { padding ->
    Column(Modifier.padding(padding).fillMaxSize()) {
      SegmentedSelector(
        label = stringResource(R.string.history_title),
        segments =
          listOf(
            Segment(
              HistoryTab.Translations,
              stringResource(R.string.history_tab_translations),
              "history_tab_translations",
            ),
            Segment(
              HistoryTab.Sessions,
              stringResource(R.string.history_tab_sessions),
              "history_tab_sessions",
            ),
          ),
        selected = selectedTab,
        onSelect = onTabChange,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
        containerColor = LocalDevCaptionColors.current.surface,
      )
      Crossfade(
        selectedTab,
        Modifier.weight(1f).fillMaxWidth(),
        animationSpec = LocalMotion.current.enter(MotionTokens.CONTENT_FADE_MS),
        label = "history part",
      ) { tab ->
        when (tab) {
          HistoryTab.Translations ->
            TranslationList(
              state,
              zone,
              onQueryChange,
              onFavoritesOnlyChange,
              onToggleFavorite,
              onOpen,
              onDelete,
              onTryTranslate,
            )
          HistoryTab.Sessions -> sessionsContent()
        }
      }
    }
  }
}

@Composable
private fun DeletedMessage(
  visible: Boolean,
  message: String,
  onUndo: () -> Unit,
  actionTag: String,
  barTag: String,
) {
  val motion = LocalMotion.current
  val rise = with(LocalDensity.current) { MotionTokens.UndoRise.roundToPx() }
  val inset = LocalShellBottomInset.current
  AnimatedVisibility(
    visible,
    enter =
      fadeIn(motion.enter(MotionTokens.UNDO_MS)) +
        slideInVertically(motion.enter(MotionTokens.UNDO_MS)) { rise },
    exit = fadeOut(motion.enter(MotionTokens.UNDO_MS)),
  ) {
    UndoBar(
      message,
      stringResource(R.string.history_undo),
      onUndo,
      actionTestTag = actionTag,
      modifier =
        Modifier.padding(start = 16.dp, end = 16.dp, bottom = 20.dp + inset).testTag(barTag),
    )
  }
}

@Composable
private fun TranslationList(
  state: HistoryUiState,
  zone: ZoneId,
  onQueryChange: (String) -> Unit,
  onFavoritesOnlyChange: (Boolean) -> Unit,
  onToggleFavorite: (Long, Boolean) -> Unit,
  onOpen: (HistoryItem) -> Unit,
  onDelete: (HistoryItem) -> Unit,
  onTryTranslate: () -> Unit,
) {
  if (state.nothingSaved) {
    EmptyState(
      R.drawable.ic_tab_history,
      stringResource(R.string.history_empty_title),
      stringResource(R.string.history_empty_body),
      Modifier.testTag("history_empty"),
    ) {
      GradientPillButton(
        stringResource(R.string.history_empty_action),
        onTryTranslate,
        Modifier.testTag("history_empty_action"),
      )
    }
    return
  }
  val today =
    remember(state.nowMillis, zone) {
      Instant.ofEpochMilli(state.nowMillis).atZone(zone).toLocalDate()
    }
  val groups =
    remember(state.items, state.nowMillis, zone) { groupByDay(state.items, state.nowMillis, zone) }
  Column(Modifier.fillMaxSize()) {
    HistorySearchField(
      state.query,
      onQueryChange,
      Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).testTag("history_search"),
    )
    Row(
      Modifier.padding(horizontal = 16.dp, vertical = 8.dp).selectableGroup(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      FilterPill(
        stringResource(R.string.history_filter_all),
        selected = !state.favoritesOnly,
        onClick = { onFavoritesOnlyChange(false) },
        modifier = Modifier.testTag("history_filter_all"),
      )
      FilterPill(
        stringResource(R.string.history_favorite),
        selected = state.favoritesOnly,
        onClick = { onFavoritesOnlyChange(true) },
        modifier = Modifier.testTag("history_filter_favorites"),
      )
    }
    LazyColumn(
      Modifier.fillMaxSize().testTag("history_list"),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp).plusShellBottom(),
    ) {
      // Search results and favourites are one card without day headers, as in the mockups.
      val flat = state.query.isNotBlank() || state.favoritesOnly
      groups.forEachIndexed { index, group ->
        if (!flat)
          item(key = "day_${group.day}", contentType = "day") {
            HistoryDayHeader(historyDayLabel(group.day, today))
          }
        rows(
          group,
          state.query,
          today,
          zone,
          showDay = flat,
          startsCard = !flat || index == 0,
          endsCard = !flat || index == groups.lastIndex,
          onToggleFavorite,
          onOpen,
          onDelete,
        )
      }
    }
  }
}

private fun LazyListScope.rows(
  group: HistoryDayGroup,
  query: String,
  today: LocalDate,
  zone: ZoneId,
  showDay: Boolean,
  startsCard: Boolean,
  endsCard: Boolean,
  onToggleFavorite: (Long, Boolean) -> Unit,
  onOpen: (HistoryItem) -> Unit,
  onDelete: (HistoryItem) -> Unit,
) {
  itemsIndexed(group.items, key = { _, item -> item.id }, contentType = { _, _ -> "row" }) {
    index,
    item ->
    val time = SessionFormat.startTime(item.createdAt, zone)
    SwipeToDelete(onDelete = { onDelete(item) }) {
      HistoryRow(
        item,
        query,
        time =
          if (showDay && group.day != HistoryDay.Today)
            "${historyDayLabel(group.day, today)}, $time"
          else time,
        first = startsCard && index == 0,
        last = endsCard && index == group.items.lastIndex,
        onOpen = { onOpen(item) },
        onToggleFavorite = onToggleFavorite,
        onDelete = { onDelete(item) },
      )
    }
  }
}

/** A pill inside a 48dp touch target. */
@Composable
private fun FilterPill(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  Box(
    modifier
      .clip(PillShape)
      .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
      .heightIn(min = 48.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      label,
      style = MaterialTheme.typography.labelMedium,
      color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
      modifier =
        Modifier.background(
            if (selected) scheme.primaryContainer else LocalDevCaptionColors.current.surface,
            PillShape,
          )
          .padding(horizontal = 14.dp, vertical = 8.dp),
    )
  }
}
