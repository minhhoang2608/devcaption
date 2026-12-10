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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

@Composable
fun HistoryRoute(repository: HistoryRepository, onBack: () -> Unit) {
  val vm: HistoryViewModel = viewModel(factory = HistoryViewModel.factory(repository))
  val state by vm.state.collectAsStateWithLifecycle()
  HistoryScreen(
    state = state,
    onQueryChange = vm::onQueryChange,
    onToggleFavoritesOnly = vm::onToggleFavoritesOnly,
    onToggleFavorite = vm::onToggleFavorite,
    onDelete = vm::onDelete,
    onBack = onBack,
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
) {
  Scaffold(
    modifier = modifier.semantics { testTagsAsResourceId = true }.testTag("screen_history"),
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
      OutlinedTextField(
        value = state.query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.history_search)) },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("history_search"),
      )
      FilterChip(
        selected = state.favoritesOnly,
        onClick = onToggleFavoritesOnly,
        label = { Text(stringResource(R.string.history_favorites_only)) },
        modifier =
          Modifier.padding(horizontal = 16.dp, vertical = 8.dp).testTag("history_filter_favorites"),
      )
      LazyColumn(Modifier.fillMaxSize()) {
        items(state.items, key = { it.id }) { item ->
          HistoryRow(item, onToggleFavorite, onDelete)
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
    Modifier.fillMaxWidth().padding(start = 16.dp).testTag("history_item_${item.id}"),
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
