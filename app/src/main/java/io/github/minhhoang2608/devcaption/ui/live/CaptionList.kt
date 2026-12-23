package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.LiveCaptionItem
import io.github.minhhoang2608.devcaption.domain.SpeakerInfo
import io.github.minhhoang2608.devcaption.domain.SpeakerLabels
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.MotionTokens
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** The list of plain captions, none hidden. */
@Composable
@JvmName("CaptionListOfCaptions")
fun CaptionList(
  captions: List<Caption>,
  viSp: Int,
  enSp: Int,
  modifier: Modifier = Modifier,
  speakers: Map<Int, SpeakerInfo> = emptyMap(),
  onSpeakerClick: ((Int) -> Unit)? = null,
  showLatency: Boolean = false,
) {
  val items = remember(captions) { captions.map { LiveCaptionItem.Card(it) } }
  CaptionList(items, viSp, enSp, modifier, speakers, onSpeakerClick, showLatency)
}

@Composable
fun CaptionList(
  items: List<LiveCaptionItem>,
  viSp: Int,
  enSp: Int,
  modifier: Modifier = Modifier,
  speakers: Map<Int, SpeakerInfo> = emptyMap(),
  onSpeakerClick: ((Int) -> Unit)? = null,
  showLatency: Boolean = false,
  onHiddenClick: ((LiveCaptionItem.Hidden) -> Unit)? = null,
) {
  val listState = rememberLazyListState()
  // Remembered: a new instance on every recomposition would make every row recompose too.
  val labelFormat = stringResource(R.string.live_speaker_label)
  val speakerLabels = remember(labelFormat) { SpeakerLabels(labelFormat) }
  // An interim update leaves every parameter of the finished rows as it was, so only the interim
  // line recomposes.
  val newestId =
    items
      .lastOrNull { it is LiveCaptionItem.Card && !it.caption.isInterim }
      ?.let { (it as LiveCaptionItem.Card).caption.id }
  val motion = LocalMotion.current
  val atBottom by remember {
    derivedStateOf {
      val info = listState.layoutInfo
      val last = info.visibleItemsInfo.lastOrNull()
      last == null || (last.index >= info.totalItemsCount - 1 && !listState.canScrollForward)
    }
  }
  var followLatest by remember { mutableStateOf(true) }
  var dragging by remember { mutableStateOf(false) }

  // TalkBack, a keyboard or a mouse wheel scrolls up without a drag: stop following. Only such user
  // scrolls reach a nested scroll parent. The follow loop below scrolls the state directly, so it
  // never counts as the user.
  val userScroll = remember {
    object : NestedScrollConnection {
      override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
      ): Offset {
        if (consumed.y > 0f) followLatest = false
        return Offset.Zero
      }
    }
  }
  // The user drags the list: stop following, even before it moves. Resting at the bottom again:
  // follow.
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
  LaunchedEffect(listState, motion) {
    snapshotFlow { if (followLatest) distanceToEnd(listState.layoutInfo) else null }
      .collect { distance ->
        if (distance == null || distance == FollowDistance.None) return@collect
        try {
          val lastIndex = listState.layoutInfo.totalItemsCount - 1
          when (distance) {
            FollowDistance.NextItem -> listState.animateScrollToItem(lastIndex)
            is FollowDistance.Pixels ->
              listState.animateScrollBy(
                distance.px.toFloat(),
                motion.enter(MotionTokens.CAPTION_MS),
              )
            // A large offset is clamped, so the whole last item ends at the bottom edge.
            FollowDistance.Far -> listState.scrollToItem(lastIndex, 100_000)
            FollowDistance.None -> Unit
          }
        } catch (e: CancellationException) {
          currentCoroutineContext().ensureActive()
          // Only a user scroll interrupts the animation. Stop now, or the next caption would cancel
          // that scroll before it has moved the list.
          if (!atBottom) followLatest = false
        }
      }
  }

  Box(modifier.fillMaxSize()) {
    LazyColumn(
      state = listState,
      modifier = Modifier.fillMaxSize().nestedScroll(userScroll),
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      items(
        items,
        key = { it.key },
        contentType = {
          when {
            it is LiveCaptionItem.Hidden -> "hidden"
            (it as LiveCaptionItem.Card).caption.isInterim -> "interim"
            else -> "card"
          }
        },
      ) { item ->
        when (item) {
          is LiveCaptionItem.Hidden -> HiddenOwnRow(onClick = { onHiddenClick?.invoke(item) })
          is LiveCaptionItem.Card ->
            if (item.caption.isInterim) {
              InterimCaption(item.caption, viSp, enSp, speakerLabels, speakers)
            } else {
              CaptionCard(
                item.caption,
                newest = item.caption.id == newestId,
                viSp,
                enSp,
                speakerLabels,
                speakers,
                onSpeakerClick,
                showLatency,
              )
            }
        }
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
