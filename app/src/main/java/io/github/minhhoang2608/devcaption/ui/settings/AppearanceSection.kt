package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.ThemeMode
import io.github.minhhoang2608.devcaption.ui.components.Segment
import io.github.minhhoang2608.devcaption.ui.components.SegmentedSelector

/** Group "Giao diện": the colour mode selector and what the picked mode does. */
@Composable
fun AppearanceSection(mode: ThemeMode, onMode: (ThemeMode) -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(stringResource(R.string.settings_appearance), style = MaterialTheme.typography.titleMedium)
    Column(
      Modifier.fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium)
        .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 16.dp)
    ) {
      val title = stringResource(R.string.settings_theme_mode)
      Text(title, style = MaterialTheme.typography.bodyLarge)
      SegmentedSelector(
        label = title,
        segments =
          listOf(
            Segment(ThemeMode.LIGHT, stringResource(R.string.theme_light), "pref_theme_light"),
            Segment(ThemeMode.DARK, stringResource(R.string.theme_dark), "pref_theme_dark"),
            Segment(ThemeMode.AUTO, stringResource(R.string.theme_auto), "pref_theme_auto"),
          ),
        selected = mode,
        onSelect = onMode,
        modifier = Modifier.padding(top = 10.dp),
      )
      Text(
        stringResource(
          when (mode) {
            ThemeMode.LIGHT -> R.string.theme_light_description
            ThemeMode.DARK -> R.string.theme_dark_description
            ThemeMode.AUTO -> R.string.theme_auto_description
          }
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp).testTag("pref_theme_description"),
      )
    }
  }
}
