package io.github.minhhoang2608.devcaption.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R

/** An action on an [ErrorBanner], drawn as a filled pill button. */
internal data class BannerAction(val label: String, val tag: String, val onClick: () -> Unit)

private const val STACK_FONT_SCALE = 1.3f

/**
 * Error banner at the top of a screen (the bar of the mockup LiveNoCredit): a rounded box in the
 * alert colours with 16dp beside it and an optional pill action. At a large font the action goes
 * under the text, so that no word breaks. With two actions the text and × share the first line and
 * the buttons wrap below at any font scale.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ErrorBanner(
  text: String,
  modifier: Modifier = Modifier,
  textModifier: Modifier = Modifier,
  action: BannerAction? = null,
  secondaryAction: BannerAction? = null,
  onClose: (() -> Unit)? = null,
  closeDescription: String = "",
  closeTag: String = "banner_close",
) {
  val scheme = MaterialTheme.colorScheme
  val box =
    Modifier.padding(horizontal = 16.dp)
      .then(modifier)
      .fillMaxWidth()
      .background(scheme.errorContainer, RoundedCornerShape(18.dp))
      // The action is 44dp high in a 48dp touch area, so 4dp here are the 6dp of the mockup.
      .padding(start = 16.dp, end = if (action == null) 16.dp else 6.dp, top = 4.dp, bottom = 4.dp)
  val message: @Composable (Modifier) -> Unit = {
    Text(
      text,
      style = MaterialTheme.typography.labelLarge,
      color = scheme.onErrorContainer,
      modifier =
        it
          .then(textModifier)
          .semantics { liveRegion = LiveRegionMode.Polite }
          .padding(vertical = 6.dp),
    )
  }
  if (secondaryAction != null) {
    // Two actions: text and × on line 1, the buttons below (wrapping when too narrow), so the
    // text is never squeezed between the buttons.
    Column(box, verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Row(verticalAlignment = Alignment.Top) {
        message(Modifier.weight(1f))
        onClose?.let { CloseButton(it, closeDescription, closeTag) }
      }
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        ActionButton(secondaryAction, singleLine = true)
        action?.let { ActionButton(it, singleLine = true) }
      }
    }
  } else if (LocalDensity.current.fontScale > STACK_FONT_SCALE) {
    Column(box) {
      message(Modifier.fillMaxWidth())
      Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
        secondaryAction?.let { ActionButton(it) }
        action?.let { ActionButton(it) }
        onClose?.let { CloseButton(it, closeDescription, closeTag) }
      }
    }
  } else {
    Row(
      box,
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      message(Modifier.weight(1f))
      secondaryAction?.let { ActionButton(it) }
      action?.let { ActionButton(it) }
      onClose?.let { CloseButton(it, closeDescription, closeTag) }
    }
  }
}

@Composable
private fun CloseButton(onClose: () -> Unit, description: String, tag: String) {
  IconButton(onClick = onClose, modifier = Modifier.testTag(tag)) {
    Icon(
      painterResource(R.drawable.ic_close),
      contentDescription = description,
      tint = MaterialTheme.colorScheme.onErrorContainer,
    )
  }
}

@Composable
private fun ActionButton(
  action: BannerAction,
  modifier: Modifier = Modifier,
  singleLine: Boolean = false,
) {
  Button(
    onClick = action.onClick,
    shape = PillShape,
    colors =
      ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
      ),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    modifier = modifier.testTag(action.tag).heightIn(min = 44.dp),
  ) {
    Text(
      action.label,
      fontWeight = FontWeight.Bold,
      softWrap = !singleLine,
      maxLines = if (singleLine) 1 else Int.MAX_VALUE,
    )
  }
}
