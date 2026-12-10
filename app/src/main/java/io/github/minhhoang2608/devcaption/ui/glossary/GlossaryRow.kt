package io.github.minhhoang2608.devcaption.ui.glossary

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.GlossaryEntry
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors

@Composable
fun GlossaryRow(
  entry: GlossaryEntry,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val meaning = listOfNotNull(entry.translation.ifBlank { null }, entry.note?.ifBlank { null })
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .clickable(onClick = onEdit)
        .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(entry.term, fontSize = 14.sp, fontWeight = FontWeight.Bold)
      Text(
        meaning.joinToString(" · "),
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    val colors = LocalDevCaptionColors.current
    val (bg, fg, label) =
      if (entry.keepEnglish)
        Triple(
          MaterialTheme.colorScheme.primaryContainer,
          MaterialTheme.colorScheme.primary,
          R.string.glossary_keep_en,
        )
      else Triple(colors.termBg, colors.termFg, R.string.glossary_translate_vi)
    Text(
      stringResource(label),
      color = fg,
      fontSize = 11.sp,
      fontWeight = FontWeight.Bold,
      modifier =
        Modifier.clip(RoundedCornerShape(50))
          .background(bg)
          .padding(horizontal = 8.dp, vertical = 2.dp),
    )
    IconButton(onClick = onDelete, modifier = Modifier.testTag("glossary_delete_${entry.id}")) {
      Icon(
        painterResource(R.drawable.ic_delete),
        contentDescription = stringResource(R.string.glossary_delete),
      )
    }
  }
}
