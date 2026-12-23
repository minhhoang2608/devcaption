package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors

/** From this font scale on, a tile needs the whole width. */
private const val SINGLE_COLUMN_FONT_SCALE = 1.5f

@Composable
fun UsageStatsRoute(modifier: Modifier = Modifier) {
  val vm: UsageStatsViewModel = viewModel(factory = UsageStatsViewModel.Factory)
  val state by vm.state.collectAsStateWithLifecycle()
  UsageStatsScreen(state, modifier)
}

@Composable
fun UsageStatsScreen(state: UsageStatsUiState, modifier: Modifier = Modifier) {
  Column(
    modifier
      .fillMaxSize()
      .testTag("screen_usage_stats")
      .verticalScroll(rememberScrollState())
      .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    if (!state.loading) {
      ChartCard(state)
      Tiles(state)
    }
  }
}

@Composable
private fun ChartCard(state: UsageStatsUiState) {
  Column(
    Modifier.fillMaxWidth()
      .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium)
      .padding(18.dp)
  ) {
    Text(
      stringResource(R.string.stats_llm_total, state.llmTotal),
      style = MaterialTheme.typography.displaySmall.copy(fontSize = 34.sp, lineHeight = 38.sp),
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.testTag("usage_total"),
    )
    Text(
      stringResource(R.string.stats_period),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(top = 4.dp),
    )
    UsageChart(state.bars, Modifier.padding(top = 18.dp))
  }
}

private class Tile(
  val value: String,
  val label: Int,
  val background: Color,
  val content: Color,
  val testTag: String,
)

@Composable
private fun Tiles(state: UsageStatsUiState) {
  val colors = LocalDevCaptionColors.current
  val scheme = MaterialTheme.colorScheme
  val tiles =
    listOf(
      Tile(
        state.offlineCalls,
        R.string.stats_offline,
        colors.warning,
        colors.onWarning,
        "usage_offline",
      ),
      Tile(
        state.deepgramMinutes,
        R.string.stats_deepgram,
        colors.containerAlt,
        colors.onContainerAlt,
        "usage_deepgram",
      ),
      Tile(
        state.sonioxMinutes,
        R.string.stats_soniox,
        colors.alert,
        colors.onAlert,
        "usage_soniox",
      ),
      Tile(
        state.remainingToday ?: "–",
        R.string.stats_remaining,
        scheme.primaryContainer,
        scheme.onPrimaryContainer,
        "usage_remaining",
      ),
    )
  val perRow = if (LocalDensity.current.fontScale >= SINGLE_COLUMN_FONT_SCALE) 1 else 2
  tiles.chunked(perRow).forEach { row ->
    Row(
      Modifier.fillMaxWidth().height(IntrinsicSize.Min),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      row.forEach { TileCard(it, Modifier.weight(1f).fillMaxHeight()) }
    }
  }
}

@Composable
private fun TileCard(tile: Tile, modifier: Modifier) {
  Column(
    modifier
      .background(tile.background, MaterialTheme.shapes.medium)
      .testTag(tile.testTag)
      .semantics(mergeDescendants = true) {}
      .padding(horizontal = 18.dp, vertical = 16.dp)
  ) {
    Text(tile.value, style = MaterialTheme.typography.headlineSmall, color = tile.content)
    Text(
      stringResource(tile.label),
      style = MaterialTheme.typography.labelLarge,
      color = tile.content,
    )
  }
}
