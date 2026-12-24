package io.github.minhhoang2608.devcaption.ui.glossary

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.GlossaryEntry
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.PillShape

private val CardRadius = 24.dp

/** One entry. The rows of a list form one card: [isFirst] and [isLast] round its corners. */
@Composable
fun GlossaryRow(
  entry: GlossaryEntry,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
  isFirst: Boolean = true,
  isLast: Boolean = true,
) {
  val colors = LocalDevCaptionColors.current
  val scheme = MaterialTheme.colorScheme
  val deleteLabel = stringResource(R.string.glossary_delete)
  val meaning = listOfNotNull(entry.translation.ifBlank { null }, entry.note?.ifBlank { null })
  val top = if (isFirst) CardRadius else 0.dp
  val bottom = if (isLast) CardRadius else 0.dp
  // Beside a large text the label would leave no room for the term.
  val labelBelow = LocalDensity.current.fontScale >= 1.5f
  Column(modifier.clip(RoundedCornerShape(top, top, bottom, bottom)).background(scheme.surface)) {
    if (!isFirst) {
      Box(
        Modifier.fillMaxWidth()
          .height(1.dp)
          .background(colors.divider)
          .testTag("glossary_divider_${entry.id}")
      )
    }
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .heightIn(min = 64.dp)
          .semantics {
            customActions =
              listOf(
                CustomAccessibilityAction(deleteLabel) {
                  onDelete()
                  true
                }
              )
          }
          .clickable(onClick = onEdit)
          .padding(start = 18.dp, top = 8.dp, bottom = 8.dp, end = 18.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(entry.term, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
        if (meaning.isNotEmpty()) {
          Text(
            meaning.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
          )
        }
        if (labelBelow) GlossaryTag(entry.keepEnglish, Modifier.padding(top = 4.dp))
      }
      if (!labelBelow) GlossaryTag(entry.keepEnglish)
    }
  }
}

@Composable
private fun GlossaryTag(keepEnglish: Boolean, modifier: Modifier = Modifier) {
  val (bg, fg) =
    glossaryTagColors(keepEnglish, MaterialTheme.colorScheme, LocalDevCaptionColors.current)
  Text(
    stringResource(if (keepEnglish) R.string.glossary_keep_en else R.string.glossary_translate_vi),
    color = fg,
    style = MaterialTheme.typography.labelMedium,
    maxLines = 1,
    modifier = modifier.background(bg, PillShape).padding(horizontal = 11.dp, vertical = 4.dp),
  )
}

internal fun glossaryTagColors(
  keepEnglish: Boolean,
  scheme: ColorScheme,
  colors: DevCaptionColors,
): Pair<Color, Color> =
  if (keepEnglish) scheme.primaryContainer to scheme.onPrimaryContainer
  else colors.containerAlt to colors.onContainerAlt
