package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.domain.SpeakerLabels
import io.github.minhhoang2608.devcaption.domain.TranscriptExporter
import io.github.minhhoang2608.devcaption.domain.TranscriptSegment
import io.github.minhhoang2608.devcaption.domain.highlightRanges
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors

/** One caption. [first] and [last] round the ends of the card that the captions form together. */
@Composable
internal fun TranscriptSegmentItem(
  segment: TranscriptSegment,
  speakerName: String,
  avatarText: String,
  query: String,
  first: Boolean,
  last: Boolean,
) {
  val colors = LocalDevCaptionColors.current
  val speakerColor = colors.speakers[SpeakerLabels.paletteSlot(segment.speakerIndex)]
  val typography = MaterialTheme.typography
  val muted = MaterialTheme.colorScheme.onSurfaceVariant
  Row(
    Modifier.fillMaxWidth()
      .background(colors.surface, cardRowShape(first, last))
      .testTag("transcript_segment_${segment.id}")
      .padding(
        start = 16.dp,
        end = 16.dp,
        top = if (first) 18.dp else 12.dp,
        bottom = if (last) 18.dp else 12.dp,
      ),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Avatar(avatarText, speakerColor, Modifier.testTag("transcript_avatar_${segment.id}"))
    Column(Modifier.weight(1f)) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          speakerName,
          Modifier.weight(1f).testTag("transcript_name_${segment.id}"),
          style = typography.bodySmall,
          fontWeight = FontWeight.Bold,
          color = speakerColor,
        )
        Text(
          TranscriptExporter.offset(segment.startMs),
          Modifier.testTag("transcript_time_${segment.id}"),
          style = typography.bodySmall,
          color = muted,
        )
      }
      segment.textVi
        ?.takeIf { it.isNotBlank() }
        ?.let {
          CaptionText(
            it,
            query,
            typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 23.sp),
            MaterialTheme.colorScheme.onSurface,
          )
        }
      CaptionText(
        segment.textEn,
        query,
        typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
        muted,
      )
    }
  }
}

@Composable
private fun CaptionText(text: String, query: String, style: TextStyle, color: Color) {
  val matches = remember(text, query) { highlightRanges(text, query) }
  Text(highlighted(text, matches), style = style, color = color)
}

/** The name is next to it, so TalkBack skips it. The letter does not grow with the font size. */
@Composable
private fun Avatar(text: String, color: Color, modifier: Modifier = Modifier) {
  val density = LocalDensity.current
  Box(modifier.size(32.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
    Text(
      text,
      Modifier.semantics { hideFromAccessibility() },
      style =
        with(density) {
          MaterialTheme.typography.bodyMedium.copy(
            fontSize = 14.dp.toSp(),
            lineHeight = 20.dp.toSp(),
            fontWeight = FontWeight.Bold,
          )
        },
      color = LocalDevCaptionColors.current.surface,
      maxLines = 1,
    )
  }
}
