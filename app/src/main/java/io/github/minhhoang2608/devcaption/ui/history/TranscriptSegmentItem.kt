package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
fun TranscriptSegmentItem(segment: TranscriptSegment, speakerName: String) {
  val color =
    LocalDevCaptionColors.current.speakers[SpeakerLabels.paletteSlot(segment.speakerIndex)]
  val muted = MaterialTheme.colorScheme.onSurfaceVariant
  // Same caption style as Trực tiếp (`.cap`): a 4dp speaker-colour bar, text 10dp to its right.
  Row(
    Modifier.fillMaxWidth()
      .padding(horizontal = 14.dp, vertical = 6.dp)
      .height(IntrinsicSize.Min)
      .testTag("transcript_segment_${segment.id}")
  ) {
    Box(
      Modifier.width(4.dp).fillMaxHeight().background(color).testTag("transcript_bar_${segment.id}")
    )
    Column(Modifier.weight(1f).padding(start = 10.dp, top = 4.dp, bottom = 4.dp)) {
      Row {
        Text(speakerName, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color)
        Text("  " + TranscriptExporter.offset(segment.startMs), fontSize = 12.sp, color = muted)
      }
      segment.textVi
        ?.takeIf { it.isNotBlank() }
        ?.let { Text(it, fontSize = 20.sp, fontWeight = FontWeight.SemiBold) }
      Text(segment.textEn, fontSize = 14.sp, color = muted)
    }
  }
}
