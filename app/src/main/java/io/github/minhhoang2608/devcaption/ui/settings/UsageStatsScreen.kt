package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.ui.history.RowDivider

@Composable
fun UsageStatsRoute(modifier: Modifier = Modifier) {
  val vm: UsageStatsViewModel = viewModel(factory = UsageStatsViewModel.Factory)
  val state by vm.state.collectAsStateWithLifecycle()
  UsageStatsScreen(state, modifier)
}

@Composable
fun UsageStatsScreen(state: UsageStatsUiState, modifier: Modifier = Modifier) {
  Column(
    modifier =
      modifier.fillMaxSize().testTag("screen_usage_stats").verticalScroll(rememberScrollState())
  ) {
    state.rows.forEachIndexed { i, row ->
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("usage_day_$i")
      ) {
        Text(row.date, style = MaterialTheme.typography.titleMedium)
        Text(
          stringResource(R.string.stats_llm, row.llmCalls),
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.testTag("usage_llm_$i"),
        )
        Text(
          stringResource(R.string.stats_offline, row.offlineCalls),
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.testTag("usage_offline_$i"),
        )
        Text(
          stringResource(R.string.stats_deepgram, row.deepgramMinutes),
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.testTag("usage_deepgram_$i"),
        )
        Text(
          stringResource(R.string.stats_soniox, row.sonioxMinutes),
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.testTag("usage_soniox_$i"),
        )
      }
      RowDivider(Modifier.testTag("usage_divider_$i"))
    }
  }
}
