package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListLayoutInfo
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.SpeakerInfo
import io.github.minhhoang2608.devcaption.domain.SpeakerLabels
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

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
  val atBottom by remember {
    derivedStateOf {
      val info = listState.layoutInfo
      val last = info.visibleItemsInfo.lastOrNull()
      last == null || (last.index >= info.totalItemsCount - 1 && !listState.canScrollForward)
    }
  }
  var followLatest by remember { mutableStateOf(true) }
  var dragging by remember { mutableStateOf(false) }

  // The user drags the list: stop following. Resting at the bottom again: follow. Drags are read
  // from the list's interactions, so the follow animation below never counts as a user scroll.
  LaunchedEffect(listState) {
    listState.interactionSource.interactions.collect {
      when (it) {
        is DragInteraction.Start -> {
          dragging = true
          followLatest = false
        }
        is DragInteraction.Stop,
        is DragInteraction.Cancel -> dragging = false
      }
    }
  }
  LaunchedEffect(listState) {
    snapshotFlow { atBottom && !dragging }.collect { if (it) followLatest = true }
  }
  // While following, any growth below the bottom edge (a new card, a longer interim line, a
  // translation that lengthens a card above) is followed. Small moves animate, large ones jump.
  // The flow only emits when the layout changes, so a burst of interim updates moves the list once
  // per change instead of snapping on every update.
  LaunchedEffect(listState) {
    snapshotFlow { if (followLatest) distanceToEnd(listState.layoutInfo) else null }
      .collect { distance ->
        if (distance == null || distance == FollowDistance.None) return@collect
        try {
          val lastIndex = listState.layoutInfo.totalItemsCount - 1
          when (distance) {
            FollowDistance.NextItem -> listState.animateScrollToItem(lastIndex)
            is FollowDistance.Pixels -> listState.animateScrollBy(distance.px.toFloat())
            // A large offset is clamped, so the whole last item ends at the bottom edge.
            FollowDistance.Far -> listState.scrollToItem(lastIndex, 100_000)
            FollowDistance.None -> Unit
          }
        } catch (e: CancellationException) {
          // A drag interrupts the animation and stops following by itself.
          currentCoroutineContext().ensureActive()
        }
      }
  }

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
    if (!followLatest && !atBottom) {
      FilledTonalButton(
        // Following again makes the follow loop above move to the end.
        onClick = { followLatest = true },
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
  // An interim line whose speaker is not known yet keeps the bar's space (transparent) so the text
  // does not shift when the speaker arrives. The bar is drawn behind the column instead of a box
  // stretched with intrinsic height, so each row is measured once.
  val barColor = if (caption.speakerKnown) speakerColor else Color.Transparent
  Column(
    Modifier.fillMaxWidth()
      .testTag("caption_item")
      .drawBehind {
        val width = SpeakerBarWidth.toPx()
        val left = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
        drawRect(barColor, topLeft = Offset(left, 0f), size = Size(width, size.height))
      }
      .padding(start = SpeakerBarWidth + 10.dp)
  ) {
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
      if (vi != null) {
        // An on-device draft of the words still being spoken, replaced as they grow.
        Text(
          vi,
          fontSize = viSp.sp,
          fontWeight = FontWeight.SemiBold,
          fontStyle = FontStyle.Italic,
          color = muted,
          modifier = Modifier.testTag("caption_interim_draft"),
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
        // An instant on-device draft looks provisional until the real translation replaces it.
        if (caption.draft) {
          Text(
            vi,
            fontSize = viSp.sp,
            fontWeight = FontWeight.SemiBold,
            fontStyle = FontStyle.Italic,
            color = muted,
            modifier = Modifier.testTag("caption_draft"),
          )
        } else {
          Text(vi, fontSize = viSp.sp, fontWeight = FontWeight.SemiBold)
        }
      }
      Text(caption.english, fontSize = enSp.sp, color = muted)
      val latency = caption.latencyMs
      val latencyShown = showLatency && vi != null && latency != null
      // The latency line names the source, so the separate "offline" line would say it twice.
      if (vi != null && caption.source == CaptionSource.Offline && !latencyShown) {
        Text(
          stringResource(R.string.live_caption_source_offline),
          fontSize = 12.sp,
          color = muted,
          modifier = Modifier.testTag("caption_source_offline"),
        )
      }
      if (latencyShown && latency != null) {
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

private val SpeakerBarWidth = 4.dp

/** How far the list is from showing the end of its last item. */
internal sealed interface FollowDistance {
  data object None : FollowDistance

  /** The last item is just below the bottom edge. */
  data object NextItem : FollowDistance

  /** The last item is visible and [px] pixels of it are below the bottom edge. */
  data class Pixels(val px: Int) : FollowDistance

  /** More than one item, or more than a screen, is below the bottom edge. */
  data object Far : FollowDistance
}

internal fun distanceToEnd(info: LazyListLayoutInfo): FollowDistance {
  val last = info.visibleItemsInfo.lastOrNull() ?: return FollowDistance.None
  val hidden = info.totalItemsCount - 1 - last.index
  if (hidden == 1) return FollowDistance.NextItem
  if (hidden > 1) return FollowDistance.Far
  val end = info.viewportEndOffset - info.afterContentPadding
  val below = last.offset + last.size - end
  return when {
    below <= 1 -> FollowDistance.None
    below > end - info.viewportStartOffset -> FollowDistance.Far
    else -> FollowDistance.Pixels(below)
  }
}
