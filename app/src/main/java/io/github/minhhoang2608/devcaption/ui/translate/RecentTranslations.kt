package io.github.minhhoang2608.devcaption.ui.translate

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors

/** "Dịch gần đây": the newest saved translations, each opening its saved pair. */
@Composable
internal fun RecentTranslations(items: List<HistoryItem>, onOpen: (Long) -> Unit) {
  val scheme = MaterialTheme.colorScheme
  val colors = LocalDevCaptionColors.current
  Column(Modifier.testTag("translate_recent"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(
      stringResource(R.string.translate_recent),
      style = MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp, lineHeight = 20.sp),
      color = scheme.onSurface,
      modifier =
        Modifier.padding(start = 6.dp, top = 8.dp, end = 6.dp, bottom = 4.dp).semantics {
          heading()
        },
    )
    val shape = RoundedCornerShape(24.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(colors.surface)) {
      items.forEachIndexed { index, item ->
        if (index > 0) HorizontalDivider(color = colors.divider)
        Row(
          Modifier.fillMaxWidth()
            .testTag("translate_recent_${item.id}")
            .clickable { onOpen(item.id) }
            .heightIn(min = 48.dp)
            .padding(horizontal = 18.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            item.result,
            Modifier.weight(1f),
            color = scheme.onSurface,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = scheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

/**
 * Rows for "Dịch gần đây": [history] is newest first, so keeping the first row per (source text,
 * direction) shows each translation once, then the newest [limit] are kept.
 */
internal fun recentRows(history: List<HistoryItem>, limit: Int = 3): List<HistoryItem> =
  history.distinctBy { it.source to it.direction }.take(limit)
