package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.SpeakerInfo
import io.github.minhhoang2608.devcaption.domain.SpeakerLabels
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import kotlinx.coroutines.launch

@Composable
fun CaptionList(
  captions: List<Caption>,
  viSp: Int,
  enSp: Int,
  modifier: Modifier = Modifier,
  speakers: Map<Int, SpeakerInfo> = emptyMap(),
  onSpeakerClick: ((Int) -> Unit)? = null,
  showLatency: Boolean = false,
) {
  val listState = rememberLazyListState()
  // Remembered: a new instance on every recomposition would make every row recompose too.
  val labelFormat = stringResource(R.string.live_speaker_label)
  val speakerLabels = remember(labelFormat) { SpeakerLabels(labelFormat) }
  val scope = rememberCoroutineScope()
  val atBottom by remember {
    derivedStateOf {
      val info = listState.layoutInfo
      val last = info.visibleItemsInfo.lastOrNull()
      last == null || (last.index >= info.totalItemsCount - 1 && !listState.canScrollForward)
    }
  }
  var followLatest by remember { mutableStateOf(true) }
  val programmatic = remember { booleanArrayOf(false) }

  suspend fun scrollToEnd() {
    if (captions.isEmpty()) return
    programmatic[0] = true
    try {
      // A large offset is clamped, so the whole last item ends at the bottom edge.
      listState.scrollToItem(captions.lastIndex, 100_000)
    } finally {
      programmatic[0] = false
    }
  }

  // The user drags away from the bottom: stop following. Reaching the bottom again: follow.
  LaunchedEffect(listState) {
    snapshotFlow { listState.isScrollInProgress to atBottom }
      .collect { (scrolling, bottom) ->
        if (bottom) followLatest = true else if (scrolling && !programmatic[0]) followLatest = false
      }
  }
  val tail = captions.lastOrNull()
  LaunchedEffect(captions.size, tail?.english, tail?.vietnamese) { if (followLatest) scrollToEnd() }

  Box(modifier.fillMaxSize()) {
    LazyColumn(
      state = listState,
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(captions, key = { it.id }) {
        CaptionItem(it, viSp, enSp, speakerLabels, speakers, onSpeakerClick, showLatency)
      }
    }
    if (!followLatest) {
      FilledTonalButton(
        onClick = {
          followLatest = true
          scope.launch { scrollToEnd() }
        },
        modifier =
          Modifier.align(Alignment.BottomCenter).padding(8.dp).testTag("live_latest_button"),
        shape = RoundedCornerShape(99.dp),
      ) {
        Text(stringResource(R.string.live_latest), fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
private fun CaptionItem(
  caption: Caption,
  viSp: Int,
  enSp: Int,
  speakerLabels: SpeakerLabels,
  speakers: Map<Int, SpeakerInfo>,
  onSpeakerClick: ((Int) -> Unit)?,
  showLatency: Boolean,
) {
  val muted = MaterialTheme.colorScheme.onSurfaceVariant
  val speakerColor =
    LocalDevCaptionColors.current.speakers[SpeakerLabels.paletteSlot(caption.speakerIndex)]
  val speakerName =
    speakers[caption.speakerIndex]?.name ?: speakerLabels.label(caption.speakerIndex)
  Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).testTag("caption_item")) {
    // An interim line whose speaker is not known yet keeps the bar's space (transparent) so the
    // text does not shift when the speaker arrives.
    val barModifier = Modifier.width(4.dp).fillMaxHeight()
    Box(if (caption.speakerKnown) barModifier.background(speakerColor) else barModifier)
    Column(Modifier.weight(1f).padding(start = 10.dp)) {
      val vi = caption.vietnamese
      if (caption.isInterim) {
        if (caption.speakerKnown) {
          Text(
            speakerName,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = speakerColor,
            modifier = Modifier.testTag("caption_interim_speaker"),
          )
        }
        Text(caption.english, fontSize = enSp.sp, fontStyle = FontStyle.Italic, color = muted)
      } else {
        Text(
          speakerName,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = speakerColor,
          modifier =
            (if (onSpeakerClick != null)
                Modifier.clickable(role = Role.Button) { onSpeakerClick(caption.speakerIndex) }
              else Modifier)
              .testTag("caption_speaker"),
        )
        if (vi != null) {
          Text(vi, fontSize = viSp.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(caption.english, fontSize = enSp.sp, color = muted)
        if (vi != null && caption.source == CaptionSource.Offline) {
          Text(
            stringResource(R.string.live_caption_source_offline),
            fontSize = 12.sp,
            color = muted,
            modifier = Modifier.testTag("caption_source_offline"),
          )
        }
        val latency = caption.latencyMs
        if (showLatency && vi != null && latency != null) {
          val engine =
            if (caption.source == CaptionSource.Offline) {
              stringResource(R.string.live_caption_source_offline)
            } else {
              stringResource(R.string.live_caption_source_online)
            }
          Text(
            stringResource(R.string.live_caption_latency, formatLatencySeconds(latency), engine),
            fontSize = 12.sp,
            color = muted,
            modifier = Modifier.testTag("caption_latency"),
          )
        }
      }
    }
  }
}
