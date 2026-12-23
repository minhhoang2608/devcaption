package io.github.minhhoang2608.devcaption.ui.glossary

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.PillShape
import io.github.minhhoang2608.devcaption.ui.theme.cssGradientLine

@Composable
internal fun GlossarySearchField(
  query: String,
  totalCount: Int,
  onQueryChange: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val hint = stringResource(R.string.glossary_search_hint, totalCount)
  val textStyle = MaterialTheme.typography.bodyMedium
  BasicTextField(
    value = query,
    onValueChange = onQueryChange,
    singleLine = true,
    textStyle = textStyle.copy(color = scheme.onSurface),
    cursorBrush = SolidColor(scheme.primary),
    modifier =
      modifier
        .fillMaxWidth()
        .background(scheme.surface, PillShape)
        // With text in the field a description would replace the text for TalkBack.
        .semantics { if (query.isEmpty()) contentDescription = hint }
        .testTag("glossary_search"),
    decorationBox = { field ->
      Row(
        Modifier.heightIn(min = 52.dp).padding(horizontal = 18.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          painterResource(R.drawable.ic_search),
          contentDescription = null,
          Modifier.size(22.dp),
          scheme.onSurfaceVariant,
        )
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
          if (query.isEmpty()) {
            Text(
              hint,
              style = textStyle,
              color = scheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          field()
        }
      }
    },
  )
}

@Composable
internal fun GlossaryFilterChips(
  selected: GlossaryFilter,
  onSelect: (GlossaryFilter) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier
      .fillMaxWidth()
      // Large fonts make the chips wider than the screen.
      .horizontalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 8.dp)
      .selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    GlossaryFilter.entries.forEach { filter ->
      val label =
        when (filter) {
          GlossaryFilter.ALL -> R.string.glossary_filter_all
          GlossaryFilter.KEEP_EN -> R.string.glossary_keep_en
          GlossaryFilter.TRANSLATE_VI -> R.string.glossary_translate_vi
        }
      val (bg, fg) = filterChipColors(filter == selected, MaterialTheme.colorScheme)
      Box(
        Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
          .clip(PillShape)
          .selectable(
            selected = filter == selected,
            role = Role.RadioButton,
            onClick = { onSelect(filter) },
          )
          .testTag("glossary_filter_${filter.name.lowercase()}"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          stringResource(label),
          style = MaterialTheme.typography.labelMedium,
          color = fg,
          maxLines = 1,
          modifier = Modifier.background(bg, PillShape).padding(horizontal = 14.dp, vertical = 8.dp),
        )
      }
    }
  }
}

/** Background and text colour of a filter chip. */
internal fun filterChipColors(selected: Boolean, scheme: ColorScheme): Pair<Color, Color> =
  if (selected) scheme.primaryContainer to scheme.onPrimaryContainer
  else scheme.surface to scheme.onSurface

/** The main button of the design: a pill on the 100° gradient. */
@Composable
internal fun GlossaryGradientButton(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  @DrawableRes icon: Int? = R.drawable.ic_add,
) {
  val colors = LocalDevCaptionColors.current
  Row(
    modifier
      .heightIn(min = 48.dp)
      .clip(PillShape)
      .drawBehind {
        val (start, end) = cssGradientLine(100f, size)
        drawRect(Brush.linearGradient(listOf(colors.gradStart, colors.gradEnd), start, end))
      }
      .clickable(role = Role.Button, onClick = onClick)
      .padding(horizontal = 20.dp, vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (icon != null) {
      Icon(painterResource(icon), contentDescription = null, Modifier.size(20.dp), colors.onGrad)
    }
    Text(
      label,
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = FontWeight.Bold,
      color = colors.onGrad,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
internal fun GlossaryNoResult(query: String, onAdd: () -> Unit, modifier: Modifier = Modifier) {
  val scheme = MaterialTheme.colorScheme
  val containerAlt = LocalDevCaptionColors.current.containerAlt
  BoxWithConstraints(modifier.fillMaxWidth().testTag("glossary_no_result")) {
    // With the keyboard open there is no room for the icon: the button matters more.
    val showIcon = maxHeight >= 340.dp
    Column(
      Modifier.fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      if (showIcon) {
        Box(
          Modifier.size(104.dp).clip(CircleShape).drawBehind {
            val (start, end) = cssGradientLine(135f, size)
            drawRect(
              Brush.linearGradient(listOf(scheme.primaryContainer, containerAlt), start, end)
            )
          },
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            painterResource(R.drawable.ic_tab_glossary),
            contentDescription = null,
            Modifier.size(48.dp),
            scheme.onPrimaryContainer,
          )
        }
      }
      Text(
        stringResource(R.string.glossary_empty),
        style = MaterialTheme.typography.titleLarge,
        color = scheme.onSurface,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() },
      )
      Text(
        stringResource(R.string.glossary_no_result_hint, query),
        style = MaterialTheme.typography.bodyMedium,
        color = scheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 4,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = 280.dp),
      )
      GlossaryGradientButton(
        stringResource(R.string.glossary_add_query, query),
        onAdd,
        Modifier.testTag("glossary_add_query"),
      )
    }
  }
}

@Composable
internal fun GlossarySnackbar(data: SnackbarData) {
  val scheme = MaterialTheme.colorScheme
  Snackbar(
    modifier =
      Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp)
        .testTag("glossary_snackbar"),
    action =
      data.visuals.actionLabel?.let { label ->
        @Composable {
          TextButton(
            onClick = { data.performAction() },
            colors = ButtonDefaults.textButtonColors(contentColor = scheme.inverseOnSurface),
          ) {
            Text(label, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline)
          }
        }
      },
    shape = RoundedCornerShape(20.dp),
    containerColor = scheme.inverseSurface,
    contentColor = scheme.inverseOnSurface,
  ) {
    Text(data.visuals.message, fontSize = 14.sp)
  }
}
