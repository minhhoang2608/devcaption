package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.HistoryDay
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.domain.highlightRanges
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.MotionTokens
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
internal fun historyDayLabel(day: HistoryDay, today: LocalDate): String =
  when (day) {
    HistoryDay.Today -> stringResource(R.string.history_today)
    HistoryDay.Yesterday -> stringResource(R.string.history_yesterday)
    is HistoryDay.Date -> HistoryFormat.date(day.date, today)
  }

@Composable
internal fun HistoryDayHeader(label: String, modifier: Modifier = Modifier) {
  Text(
    label,
    style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.onBackground,
    modifier =
      modifier.padding(start = 6.dp, end = 6.dp, top = 16.dp, bottom = 8.dp).semantics { heading() },
  )
}

/**
 * One translation. Rows are separate list items, so [first] and [last] round the ends of the card
 * they form together. [time] is the end of the last line.
 */
@Composable
internal fun HistoryRow(
  item: HistoryItem,
  query: String,
  time: String,
  first: Boolean,
  last: Boolean,
  onOpen: () -> Unit,
  onToggleFavorite: (Long, Boolean) -> Unit,
  onDelete: () -> Unit,
) {
  val colors = LocalDevCaptionColors.current
  val deleteLabel = stringResource(R.string.history_delete)
  val muted = MaterialTheme.colorScheme.onSurfaceVariant
  val sourceMatches = remember(item.source, query) { highlightRanges(item.source, query) }
  val resultMatches = remember(item.result, query) { highlightRanges(item.result, query) }
  Column(Modifier.fillMaxWidth().clip(cardRowShape(first, last)).background(colors.surface)) {
    if (!first)
      HorizontalDivider(
        Modifier.testTag("history_divider_${item.id}"),
        thickness = 1.dp,
        color = colors.divider,
      )
    Row(
      Modifier.fillMaxWidth()
        .clickable(onClick = onOpen)
        // TalkBack users cannot swipe the row.
        .semantics {
          customActions =
            listOf(
              CustomAccessibilityAction(deleteLabel) {
                onDelete()
                true
              }
            )
        }
        .testTag("history_item_${item.id}")
        .padding(start = 18.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
    ) {
      Column(Modifier.weight(1f)) {
        Text(
          highlighted(item.result, resultMatches),
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.testTag("history_result_${item.id}"),
        )
        Text(
          highlighted(item.source, sourceMatches),
          style = MaterialTheme.typography.bodySmall,
          color = muted,
          // A match must not be hidden behind the ellipsis.
          maxLines = if (sourceMatches.isEmpty()) 1 else Int.MAX_VALUE,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.testTag("history_source_${item.id}"),
        )
        Text(
          "${HistoryFormat.direction(item.direction)} · " +
            "${HistoryFormat.engineName(item.engine)} · $time",
          style = MaterialTheme.typography.bodySmall,
          color = muted,
          modifier = Modifier.padding(top = 4.dp).testTag("history_meta_${item.id}"),
        )
      }
      FavoriteButton(
        item.favorite,
        onToggle = { onToggleFavorite(item.id, it) },
        modifier = Modifier.testTag("history_star_${item.id}"),
      )
    }
  }
}

/** The corners of a list item that is one row of a card. */
internal fun cardRowShape(first: Boolean, last: Boolean): RoundedCornerShape {
  val top = if (first) 24.dp else 0.dp
  val bottom = if (last) 24.dp else 0.dp
  return RoundedCornerShape(top, top, bottom, bottom)
}

@Composable
internal fun highlighted(text: String, ranges: List<IntRange>): AnnotatedString {
  val scheme = MaterialTheme.colorScheme
  val style = SpanStyle(color = scheme.onPrimaryContainer, background = scheme.primaryContainer)
  return remember(text, ranges, style) {
    buildAnnotatedString {
      append(text)
      ranges.forEach { addStyle(style, it.first, it.last + 1) }
    }
  }
}

/** The star pops once when tapped (design README § Chuyển động). */
@Composable
private fun FavoriteButton(
  favorite: Boolean,
  onToggle: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val scale = remember { Animatable(1f) }
  val scope = rememberCoroutineScope()
  val motion = LocalMotion.current
  val haptic = LocalHapticFeedback.current
  IconToggleButton(
    checked = favorite,
    onCheckedChange = {
      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      if (motion.enabled)
        scope.launch {
          scale.snapTo(0.6f)
          scale.animateTo(1.18f, motion.enter(MotionTokens.POP_MS * 6 / 10))
          scale.animateTo(1f, motion.enter(MotionTokens.POP_MS * 4 / 10))
        }
      onToggle(it)
    },
    modifier = modifier.size(48.dp),
  ) {
    Icon(
      painterResource(if (favorite) R.drawable.ic_star else R.drawable.ic_star_outline),
      stringResource(R.string.history_favorite),
      Modifier.size(24.dp).graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
      },
      tint =
        if (favorite) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
