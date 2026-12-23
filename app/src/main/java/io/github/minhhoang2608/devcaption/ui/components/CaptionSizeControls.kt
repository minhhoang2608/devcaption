package io.github.minhhoang2608.devcaption.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.AppSettings
import kotlin.math.roundToInt

/** The sample sentence in the chosen caption sizes. */
@Composable
internal fun CaptionSizeSample(viSp: Int, enSp: Int, gap: Dp = 0.dp) {
  Column(verticalArrangement = Arrangement.spacedBy(gap)) {
    Text(
      stringResource(R.string.pref_caption_preview_vi),
      fontSize = viSp.sp,
      fontWeight = FontWeight.Medium,
      lineHeight = 1.35.em,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
      stringResource(R.string.pref_caption_preview_en),
      fontSize = enSp.sp,
      fontWeight = FontWeight.Normal,
      lineHeight = 1.45.em,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

/** Sets the shared caption size. [tag] marks the slider for tests. */
@Composable
internal fun CaptionSizeSlider(
  viSp: Int,
  enSp: Int,
  onCaptionSize: (Int) -> Unit,
  tag: String,
  modifier: Modifier = Modifier,
) {
  val range = AppSettings.CAPTION_SIZE_RANGE
  val title = stringResource(R.string.pref_caption_title)
  val value = stringResource(R.string.pref_caption_value, viSp, enSp)
  Row(
    modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    val mark = stringResource(R.string.pref_caption_mark)
    Text(mark, Modifier.clearAndSetSemantics {}, fontSize = 14.sp)
    Slider(
      value = viSp.toFloat(),
      onValueChange = { onCaptionSize(it.roundToInt()) },
      valueRange = range.first.toFloat()..range.last.toFloat(),
      steps = range.last - range.first - 1,
      modifier =
        Modifier.weight(1f)
          .semantics {
            contentDescription = title
            stateDescription = value
          }
          .testTag(tag),
    )
    Text(mark, Modifier.clearAndSetSemantics {}, fontSize = 22.sp, lineHeight = 1.35.em)
  }
}
