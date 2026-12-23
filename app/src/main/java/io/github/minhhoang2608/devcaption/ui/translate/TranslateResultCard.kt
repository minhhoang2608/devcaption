package io.github.minhhoang2608.devcaption.ui.translate

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.ProtectedSegments
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.ui.components.rememberPopScale
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.MotionTokens
import io.github.minhhoang2608.devcaption.ui.theme.PillShape
import kotlinx.coroutines.delay

internal const val COPIED_LABEL_MS = 1600L
private val CardShape = RoundedCornerShape(24.dp)

/** Source, translation and its actions (mockup `Translate`). */
@Composable
internal fun ResultCard(
  state: TranslateUiState,
  onCopy: () -> Unit,
  onToggleFavorite: () -> Unit,
  onShare: () -> Unit,
) {
  val colors = LocalDevCaptionColors.current
  val scheme = MaterialTheme.colorScheme
  // With an error the card only comes back after a failed translation: nothing new to show.
  val rise = rememberRise(state.result, isNew = state.error == null)
  Column(
    Modifier.fillMaxWidth()
      .graphicsLayer {
        alpha = rise.value
        translationY = (1f - rise.value) * MotionTokens.ResultRise.toPx()
      }
      .background(colors.surface, CardShape)
      .testTag("translate_result_card")
      .padding(top = 14.dp)
  ) {
    state.source?.let {
      SourceChip(it, Modifier.padding(start = 18.dp, end = 18.dp, bottom = 6.dp))
    }
    val code = remember(state.result) { ProtectedSegments.protectedRanges(state.result) }
    Text(
      withInlineCode(state.result, colors, code, scheme.onSurface, codeSize = 0.88.em),
      style = MaterialTheme.typography.bodyMedium.copy(fontSize = 17.sp, lineHeight = 25.5.sp),
      color = scheme.onSurface,
      modifier =
        Modifier.padding(start = 18.dp, top = 4.dp, end = 18.dp, bottom = 12.dp)
          .testTag("translate_result"),
    )
    Row(
      Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Box(Modifier.weight(1f)) { CopyButton(state.result, onCopy) }
      FavoriteButton(state.favorite, enabled = state.historyId != null, onToggleFavorite)
      CardIcon(
        R.drawable.ic_share,
        R.string.translate_share,
        "translate_share",
        scheme.onSurfaceVariant,
        onShare,
      )
    }
  }
}

/**
 * 0 → 1 when a new [result] arrives; already 1 when it is not [isNew] or comes back after a tab
 * switch.
 */
@Composable
private fun rememberRise(result: String, isNew: Boolean): Animatable<Float, *> {
  val motion = LocalMotion.current
  var shown by rememberSaveable { mutableStateOf<Int?>(null) }
  val key = result.hashCode()
  val rise = remember(key) { Animatable(if (motion.enabled && isNew && shown != key) 0f else 1f) }
  LaunchedEffect(rise) {
    shown = key
    rise.animateTo(1f, motion.enter(MotionTokens.RESULT_MS))
  }
  return rise
}

@Composable
internal fun SourceChip(
  source: TranslationSource,
  modifier: Modifier = Modifier,
  tag: String = "translate_source",
) {
  val colors = LocalDevCaptionColors.current
  val offline = source == TranslationSource.MLKIT
  Text(
    source.label,
    style = MaterialTheme.typography.labelMedium,
    color = if (offline) colors.onWarning else colors.onContainerAlt,
    modifier =
      modifier
        .background(if (offline) colors.warning else colors.containerAlt, PillShape)
        .padding(horizontal = 11.dp, vertical = 4.dp)
        .testTag(tag),
  )
}

/** "Sao chép", then "Đã sao chép" for a moment. */
@Composable
private fun CopyButton(result: String, onCopy: () -> Unit) {
  val scheme = MaterialTheme.colorScheme
  val haptics = LocalHapticFeedback.current
  var copies by remember(result) { mutableIntStateOf(0) }
  var copied by remember(result) { mutableStateOf(false) }
  LaunchedEffect(result, copies) {
    if (copied) {
      delay(COPIED_LABEL_MS)
      copied = false
    }
  }
  val scale = rememberPopScale(copies)
  Row(
    Modifier.testTag("translate_copy")
      .heightIn(min = 48.dp)
      .clip(PillShape)
      .background(scheme.primaryContainer)
      .clickable(role = Role.Button) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        copied = true
        copies++
        onCopy()
      }
      .padding(horizontal = 16.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(
      painterResource(R.drawable.ic_copy),
      contentDescription = null,
      modifier =
        Modifier.size(20.dp).graphicsLayer {
          scaleX = scale()
          scaleY = scale()
        },
      tint = scheme.onPrimaryContainer,
    )
    Text(
      stringResource(if (copied) R.string.translate_copied else R.string.translate_copy),
      style = MaterialTheme.typography.labelLarge,
      color = scheme.onPrimaryContainer,
    )
  }
}

@Composable
private fun FavoriteButton(favorite: Boolean, enabled: Boolean, onToggle: () -> Unit) {
  val scheme = MaterialTheme.colorScheme
  val haptics = LocalHapticFeedback.current
  var taps by remember { mutableIntStateOf(0) }
  val scale = rememberPopScale(taps)
  Box(
    Modifier.testTag("translate_favorite")
      .size(48.dp)
      .clip(PillShape)
      .toggleable(
        value = favorite,
        enabled = enabled,
        role = Role.Checkbox,
        onValueChange = {
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          taps++
          onToggle()
        },
      ),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      painterResource(if (favorite) R.drawable.ic_star else R.drawable.ic_star_outline),
      stringResource(R.string.history_favorite),
      Modifier.size(24.dp).alpha(if (enabled) 1f else DISABLED_ALPHA).graphicsLayer {
        scaleX = scale()
        scaleY = scale()
      },
      tint = if (favorite) scheme.primary else scheme.onSurfaceVariant,
    )
  }
}

/** The "Giữ thuật ngữ tiếng Anh" switch below the result; the whole row is the target. */
@Composable
internal fun KeepTermsRow(keepTerms: Boolean, onChange: (Boolean) -> Unit) {
  Row(
    Modifier.fillMaxWidth()
      .testTag("translate_keep_terms")
      .toggleable(value = keepTerms, role = Role.Switch, onValueChange = onChange)
      .heightIn(min = 48.dp)
      .padding(horizontal = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      stringResource(R.string.translate_keep_terms),
      Modifier.weight(1f),
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Switch(
      checked = keepTerms,
      onCheckedChange = null,
      colors = SwitchDefaults.colors(checkedThumbColor = LocalDevCaptionColors.current.surface),
    )
  }
}
