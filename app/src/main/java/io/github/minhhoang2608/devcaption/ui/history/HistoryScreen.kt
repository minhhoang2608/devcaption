package io.github.minhhoang2608.devcaption.ui.history

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.domain.HistoryRepository
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors

@Composable
fun HistoryRoute(
  repository: HistoryRepository,
  sessionRepository: SessionRepository,
  onOpenSession: (Long) -> Unit,
  onBack: () -> Unit,
) {
  val vm: HistoryViewModel = viewModel(factory = HistoryViewModel.factory(repository))
  val state by vm.state.collectAsStateWithLifecycle()
  val sessionsVm: SessionsViewModel =
    viewModel(factory = SessionsViewModel.factory(sessionRepository))
  val sessionsState by sessionsVm.state.collectAsStateWithLifecycle()
  var tab by rememberSaveable { mutableStateOf(HistoryTab.Translations) }
  HistoryScreen(
    state = state,
    onQueryChange = vm::onQueryChange,
    onToggleFavoritesOnly = vm::onToggleFavoritesOnly,
    onToggleFavorite = vm::onToggleFavorite,
    onDelete = vm::onDelete,
    onBack = onBack,
    selectedTab = tab,
    onTabChange = { tab = it },
    sessionsContent = {
      SessionList(
        state = sessionsState,
        onQueryChange = sessionsVm::onQueryChange,
        onRename = sessionsVm::onRename,
        onOpen = onOpenSession,
      )
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
  state: HistoryUiState,
  onQueryChange: (String) -> Unit,
  onToggleFavoritesOnly: () -> Unit,
  onToggleFavorite: (Long, Boolean) -> Unit,
  onDelete: (Long) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  selectedTab: HistoryTab = HistoryTab.Translations,
  onTabChange: (HistoryTab) -> Unit = {},
  sessionsContent: @Composable () -> Unit = {},
) {
  Scaffold(
    modifier = modifier.semantics { testTagsAsResourceId = true }.testTag("screen_history"),
    containerColor = Color.Transparent,
    topBar = {
      TopAppBar(
        title = { Text(stringResource(R.string.history_title)) },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("history_back")) {
            Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.action_back))
          }
        },
      )
    },
  ) { padding ->
    Column(Modifier.padding(padding).fillMaxSize()) {
      TabRow(selectedTabIndex = selectedTab.ordinal) {
        Tab(
          selected = selectedTab == HistoryTab.Translations,
          onClick = { onTabChange(HistoryTab.Translations) },
          text = { Text(stringResource(R.string.history_tab_translations)) },
          modifier = Modifier.testTag("history_tab_translations"),
        )
        Tab(
          selected = selectedTab == HistoryTab.Sessions,
          onClick = { onTabChange(HistoryTab.Sessions) },
          text = { Text(stringResource(R.string.history_tab_sessions)) },
          modifier = Modifier.testTag("history_tab_sessions"),
        )
      }
      if (selectedTab == HistoryTab.Sessions) {
        sessionsContent()
        return@Column
      }
      OutlinedTextField(
        value = state.query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.history_search)) },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        modifier =
          Modifier.fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 12.dp)
            .testTag("history_search"),
      )
      FilterChip(
        selected = state.favoritesOnly,
        onClick = onToggleFavoritesOnly,
        label = { Text(stringResource(R.string.history_favorites_only)) },
        modifier =
          Modifier.padding(horizontal = 14.dp, vertical = 8.dp).testTag("history_filter_favorites"),
      )
      LazyColumn(Modifier.fillMaxSize()) {
        items(state.items, key = { it.id }) { item ->
          HistoryRow(item, onToggleFavorite, onDelete)
          RowDivider(Modifier.testTag("history_divider_${item.id}"))
        }
      }
    }
  }
}

@Composable
private fun HistoryRow(
  item: HistoryItem,
  onToggleFavorite: (Long, Boolean) -> Unit,
  onDelete: (Long) -> Unit,
) {
  val muted = MaterialTheme.colorScheme.onSurfaceVariant
  val direction = if (item.direction == Direction.EN_VI) "EN → VI" else "VI → EN"
  val time =
    DateUtils.formatDateTime(
      LocalContext.current,
      item.createdAt,
      DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_ALL,
    )
  Row(
    Modifier.fillMaxWidth().padding(start = 14.dp).testTag("history_item_${item.id}"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(
      Modifier.weight(1f).padding(vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(item.result, fontSize = 14.sp, fontWeight = FontWeight.Bold)
      Text(item.source, fontSize = 12.sp, color = muted)
      Text("$direction · ${item.engine} · $time", fontSize = 12.sp, color = muted)
    }
    IconButton(
      onClick = { onToggleFavorite(item.id, !item.favorite) },
      modifier = Modifier.testTag("history_star_${item.id}"),
    ) {
      Icon(
        painterResource(if (item.favorite) R.drawable.ic_star else R.drawable.ic_star_outline),
        stringResource(R.string.history_favorite),
        tint = if (item.favorite) MaterialTheme.colorScheme.primary else muted,
      )
    }
    IconButton(
      onClick = { onDelete(item.id) },
      modifier = Modifier.testTag("history_delete_${item.id}"),
    ) {
      Icon(
        painterResource(R.drawable.ic_delete),
        stringResource(R.string.history_delete),
        tint = muted,
      )
    }
  }
}

/** 1dp list row divider inside the 14dp screen inset, as the Thuật ngữ rows (`.gl` border). */
@Composable
internal fun RowDivider(modifier: Modifier = Modifier) {
  HorizontalDivider(
    Modifier.padding(horizontal = 14.dp).then(modifier),
    thickness = 1.dp,
    color = LocalDevCaptionColors.current.divider,
  )
}
