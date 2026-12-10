package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.domain.SpeakerLabels
import io.github.minhhoang2608.devcaption.domain.TranscriptExporter
import io.github.minhhoang2608.devcaption.domain.TranscriptSegment
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors

@Composable
fun TranscriptSegmentItem(segment: TranscriptSegment, labels: SpeakerLabels) {
  val color =
    LocalDevCaptionColors.current.speakers[SpeakerLabels.paletteSlot(segment.speakerIndex)]
  val muted = MaterialTheme.colorScheme.onSurfaceVariant
  Column(
    Modifier.fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 8.dp)
      .testTag("transcript_segment_${segment.id}")
  ) {
    Row {
      Text(
        labels.label(segment.speakerIndex),
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = color,
      )
      Text("  " + TranscriptExporter.offset(segment.startMs), fontSize = 12.sp, color = muted)
    }
    segment.textVi
      ?.takeIf { it.isNotBlank() }
      ?.let { Text(it, fontSize = 20.sp, fontWeight = FontWeight.SemiBold) }
    Text(segment.textEn, fontSize = 14.sp, color = muted)
  }
}
