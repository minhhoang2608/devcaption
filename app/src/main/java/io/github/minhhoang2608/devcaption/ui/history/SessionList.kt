package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import io.github.minhhoang2608.devcaption.domain.defaultSessionStamp
import io.github.minhhoang2608.devcaption.domain.highlightRanges
import io.github.minhhoang2608.devcaption.ui.components.EmptyState
import io.github.minhhoang2608.devcaption.ui.components.GradientPillButton
import io.github.minhhoang2608.devcaption.ui.live.sessionTime
import io.github.minhhoang2608.devcaption.ui.nav.plusShellBottom
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import java.time.ZoneId

/** The "Phiên họp" part of Lịch sử (mockup `Sessions`). */
@Composable
fun SessionList(
  state: SessionsUiState,
  onQueryChange: (String) -> Unit,
  onOpen: (Long) -> Unit,
  modifier: Modifier = Modifier,
  zone: ZoneId = ZoneId.systemDefault(),
  onStartListening: () -> Unit = {},
  onDelete: (Long) -> Unit = {},
) {
  if (state.nothingSaved) {
    EmptyState(
      R.drawable.ic_tab_live,
      stringResource(R.string.sessions_empty_title),
      stringResource(R.string.sessions_empty_body),
      modifier.testTag("sessions_empty"),
    ) {
      GradientPillButton(
        stringResource(R.string.live_start),
        onStartListening,
        Modifier.testTag("sessions_empty_action"),
        icon = R.drawable.ic_tab_live,
      )
    }
    return
  }
  Column(modifier.fillMaxSize()) {
    HistorySearchField(
      state.query,
      onQueryChange,
      Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).testTag("sessions_search"),
    )
    LazyColumn(
      Modifier.fillMaxSize().testTag("sessions_list"),
      contentPadding =
        PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp).plusShellBottom(),
    ) {
      itemsIndexed(state.sessions, key = { _, session -> session.id }) { index, session ->
        val deletable = session.id != state.recordingId
        val row =
          @Composable {
            SessionRow(
              session,
              state.query,
              time = sessionTime(session.startedAtMillis, state.nowMillis, zone),
              zone = zone,
              first = index == 0,
              last = index == state.sessions.lastIndex,
              onOpen = { onOpen(session.id) },
              onDelete = if (deletable) ({ onDelete(session.id) }) else null,
            )
          }
        if (deletable) SwipeToDelete(onDelete = { onDelete(session.id) }) { row() } else row()
      }
    }
  }
}

@Composable
private fun SessionRow(
  session: SessionSummary,
  query: String,
  time: String,
  zone: ZoneId,
  first: Boolean,
  last: Boolean,
  onOpen: () -> Unit,
  onDelete: (() -> Unit)?,
) {
  val deleteLabel = stringResource(R.string.history_delete)
  val colors = LocalDevCaptionColors.current
  val muted = MaterialTheme.colorScheme.onSurfaceVariant
  val stamp = defaultSessionStamp(session.startedAtMillis, zone)
  val isDefaultName = session.title == stringResource(R.string.session_default_title, stamp)
  val matches = remember(session.title, query) { highlightRanges(session.title, query) }
  Column(Modifier.fillMaxWidth().clip(cardRowShape(first, last)).background(colors.surface)) {
    if (!first)
      HorizontalDivider(
        Modifier.testTag("session_divider_${session.id}"),
        thickness = 1.dp,
        color = colors.divider,
      )
    Row(
      Modifier.fillMaxWidth()
        .clickable(onClick = onOpen)
        // TalkBack users cannot swipe the row.
        .semantics {
          if (onDelete != null)
            customActions =
              listOf(
                CustomAccessibilityAction(deleteLabel) {
                  onDelete()
                  true
                }
              )
        }
        .testTag("session_item_${session.id}")
        .padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(Modifier.weight(1f)) {
        // Own tag: the row merges its children, so its node carries the id but not the title text.
        Text(
          highlighted(session.title, matches),
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.testTag("session_title_${session.id}"),
        )
        Text(
          if (isDefaultName) SessionFormat.durationText(session.durationSec)
          else "$time · " + SessionFormat.durationText(session.durationSec),
          style = MaterialTheme.typography.bodySmall,
          color = muted,
          modifier = Modifier.testTag("session_time_${session.id}"),
        )
        Text(
          stringResource(R.string.session_counts, session.llmCalls, session.offlineCalls),
          style = MaterialTheme.typography.bodySmall,
          color = muted,
          modifier = Modifier.testTag("session_counts_${session.id}"),
        )
      }
      Icon(
        painterResource(R.drawable.ic_chevron_right),
        contentDescription = null,
        modifier = Modifier.size(24.dp),
        tint = muted,
      )
    }
  }
}
