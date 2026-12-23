package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.SpeakerInfo
import io.github.minhhoang2608.devcaption.domain.SpeakerLabels
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors

internal val AvatarSize = 32.dp
internal val AvatarStart = 12.dp
internal val AvatarGap = 12.dp

/** How much larger the Vietnamese text of the newest sentence is. */
private const val NEWEST_EXTRA_SP = 2
private const val INTERIM_SP = 16

/**
 * A finished sentence (mockup LiveNewCaption): avatar, name, Vietnamese, English. The [newest] one
 * has a card behind it and larger Vietnamese text.
 */
@Composable
internal fun CaptionCard(
  caption: Caption,
  newest: Boolean,
  viSp: Int,
  enSp: Int,
  speakerLabels: SpeakerLabels,
  speakers: Map<Int, SpeakerInfo>,
  onSpeakerClick: ((Int) -> Unit)?,
  showLatency: Boolean,
) {
  val scheme = MaterialTheme.colorScheme
  val color = speakerColor(caption.speakerIndex)
  val customName = customName(speakers[caption.speakerIndex])
  val card =
    if (newest) {
      Modifier.background(scheme.surface, RoundedCornerShape(24.dp))
        .padding(start = AvatarStart, end = 16.dp, top = 14.dp, bottom = 14.dp)
    } else {
      Modifier.padding(start = AvatarStart, end = 4.dp)
    }
  Row(
    Modifier.fillMaxWidth().testTag("caption_item").then(card),
    horizontalArrangement = Arrangement.spacedBy(AvatarGap),
  ) {
    SpeakerAvatar(avatarText(customName, caption.speakerIndex), color)
    Column(Modifier.weight(1f).then(if (newest) Modifier.testTag("caption_newest") else Modifier)) {
      SpeakerName(
        customName ?: speakerLabels.label(caption.speakerIndex),
        color,
        (if (onSpeakerClick != null)
            Modifier.clickable(
              onClickLabel = stringResource(R.string.session_rename),
              role = Role.Button,
            ) {
              onSpeakerClick(caption.speakerIndex)
            }
          else Modifier)
          .testTag("caption_speaker"),
      )
      caption.vietnamese?.let { vi ->
        // An instant on-device draft looks provisional until the real translation replaces it.
        Text(
          vi,
          modifier = if (caption.draft) Modifier.testTag("caption_draft") else Modifier,
          color = if (caption.draft) scheme.onSurfaceVariant else scheme.onSurface,
          fontSize = (if (newest) viSp + NEWEST_EXTRA_SP else viSp).sp,
          lineHeight = 1.35.em,
          fontWeight = FontWeight.Medium,
          fontStyle = if (caption.draft) FontStyle.Italic else null,
        )
      }
      Text(
        caption.english,
        modifier = Modifier.padding(top = 2.dp),
        color = scheme.onSurfaceVariant,
        fontSize = enSp.sp,
        lineHeight = 1.45.em,
        fontWeight = FontWeight.Normal,
      )
      CaptionFootnote(caption, showLatency)
    }
  }
}

/**
 * The words still being spoken, in italics on the last line. The text starts where the text of the
 * cards starts, so the finished sentence takes its place without a sideways move.
 */
@Composable
internal fun InterimCaption(
  caption: Caption,
  viSp: Int,
  enSp: Int,
  speakerLabels: SpeakerLabels,
  speakers: Map<Int, SpeakerInfo>,
) {
  val muted = MaterialTheme.colorScheme.onSurfaceVariant
  Column(
    Modifier.fillMaxWidth()
      .testTag("caption_item")
      .padding(start = AvatarStart + AvatarSize + AvatarGap, end = 16.dp)
  ) {
    if (caption.speakerKnown) {
      SpeakerName(
        customName(speakers[caption.speakerIndex]) ?: speakerLabels.label(caption.speakerIndex),
        speakerColor(caption.speakerIndex),
        Modifier.testTag("caption_interim_speaker"),
      )
    }
    caption.vietnamese?.let { vi ->
      // An on-device draft of the words still being spoken, replaced as they grow.
      Text(
        vi,
        modifier = Modifier.testTag("caption_interim_draft"),
        color = muted,
        fontSize = viSp.sp,
        lineHeight = 1.35.em,
        fontWeight = FontWeight.Medium,
        fontStyle = FontStyle.Italic,
      )
    }
    Text(
      caption.english,
      modifier = Modifier.testTag("caption_interim"),
      color = muted,
      // Never smaller than the English of the finished sentences.
      fontSize = maxOf(INTERIM_SP, enSp).sp,
      lineHeight = 1.45.em,
      fontWeight = FontWeight.Normal,
      fontStyle = FontStyle.Italic,
    )
  }
}

/** The offline mark, or how long the translation took when that setting is on. */
@Composable
private fun CaptionFootnote(caption: Caption, showLatency: Boolean) {
  if (caption.vietnamese == null) return
  val offline = caption.source == CaptionSource.Offline
  val latency = caption.latencyMs.takeIf { showLatency }
  // The latency line names the source, so the separate "offline" line would say it twice.
  if (latency == null && !offline) return
  val source =
    stringResource(
      if (offline) R.string.live_caption_source_offline else R.string.live_caption_source_online
    )
  Text(
    if (latency == null) source
    else stringResource(R.string.live_caption_latency, formatLatencySeconds(latency), source),
    modifier =
      Modifier.testTag(if (latency == null) "caption_source_offline" else "caption_latency"),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    fontSize = 12.sp,
    lineHeight = 1.45.em,
    fontWeight = FontWeight.Normal,
  )
}

/** Decoration for TalkBack: the name next to it says the same. */
@Composable
private fun SpeakerAvatar(text: String, color: Color) {
  Box(Modifier.size(AvatarSize).background(color, CircleShape), Alignment.Center) {
    Text(
      text,
      modifier = Modifier.testTag("caption_avatar").semantics { hideFromAccessibility() },
      color = MaterialTheme.colorScheme.surface,
      // The circle does not grow with the font size, so its letter does not either.
      fontSize = with(LocalDensity.current) { 14.dp.toSp() },
      lineHeight = 1.2.em,
      fontWeight = FontWeight.Bold,
      maxLines = 1,
      softWrap = false,
    )
  }
}

@Composable
private fun SpeakerName(name: String, color: Color, modifier: Modifier) {
  Text(
    name,
    modifier = modifier,
    color = color,
    fontSize = 13.sp,
    lineHeight = 1.45.em,
    fontWeight = FontWeight.Bold,
  )
}

@Composable
private fun speakerColor(index: Int): Color =
  LocalDevCaptionColors.current.speakers[SpeakerLabels.paletteSlot(index)]

private fun customName(info: SpeakerInfo?): String? = info?.name?.trim()?.takeIf { it.isNotEmpty() }

/** The first letter of [customName], or the number of the speaker without one. */
internal fun avatarText(customName: String?, speakerIndex: Int): String =
  if (customName.isNullOrBlank()) "${speakerIndex + 1}"
  else String(Character.toChars(Character.toUpperCase(customName.trim().codePointAt(0))))
