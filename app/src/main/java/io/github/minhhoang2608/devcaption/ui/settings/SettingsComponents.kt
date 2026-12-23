package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.MotionTokens

/** A titled group of Cài đặt: the heading and one card with [content]. */
@Composable
fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      title,
      style = MaterialTheme.typography.titleSmall,
      modifier = Modifier.padding(start = 6.dp, top = 6.dp).semantics { heading() },
    )
    SettingsCard(content)
  }
}

@Composable
fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
  Column(
    Modifier.fillMaxWidth()
      .clip(MaterialTheme.shapes.medium)
      .background(MaterialTheme.colorScheme.surface),
    content = content,
  )
}

/** The line between two rows of a [SettingsCard]. */
@Composable
fun SettingsDivider(modifier: Modifier = Modifier) {
  HorizontalDivider(modifier, thickness = 1.dp, color = LocalDevCaptionColors.current.divider)
}

/** A row that opens a sub-screen. */
@Composable
fun SettingsLinkRow(
  title: String,
  subtitle: String?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  RowContent(title, subtitle, modifier.clickable(role = Role.Button, onClick = onClick)) {
    Chevron()
  }
}

/** A row that does something at once. */
@Composable
fun SettingsActionRow(title: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
  RowContent(title, null, modifier.clickable(role = Role.Button, onClick = onClick))
}

@Composable
fun SettingsSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  RowContent(
    title,
    subtitle,
    modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
  ) {
    Switch(checked = checked, onCheckedChange = null)
  }
}

/** A row that shows its value and opens the editor in [content] right below it. */
@Composable
fun SettingsExpandableRow(
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  var open by rememberSaveable { mutableStateOf(false) }
  val turn by
    animateFloatAsState(
      if (open) 90f else 0f,
      LocalMotion.current.move(MotionTokens.SELECT_MS),
      label = "chevron",
    )
  RowContent(
    title,
    subtitle,
    modifier
      .clickable(role = Role.Button) { open = !open }
      .semantics {
        // TalkBack says "collapsed" or "expanded" from these.
        if (open)
          collapse {
            open = false
            true
          }
        else
          expand {
            open = true
            true
          }
      },
  ) {
    Chevron(Modifier.graphicsLayer { rotationZ = turn })
  }
  if (open)
    Column(
      Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 12.dp),
      content = content,
    )
}

@Composable
private fun RowContent(
  title: String,
  subtitle: String?,
  modifier: Modifier,
  trailing: @Composable () -> Unit = {},
) {
  Row(
    modifier
      .fillMaxWidth()
      .heightIn(min = 60.dp)
      .padding(start = 18.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Column(Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.bodyLarge)
      subtitle?.let {
        Text(
          it,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    trailing()
  }
}

@Composable
private fun Chevron(modifier: Modifier = Modifier) {
  Icon(
    painterResource(R.drawable.ic_chevron_right),
    contentDescription = null,
    modifier = modifier,
    tint = MaterialTheme.colorScheme.onSurfaceVariant,
  )
}
