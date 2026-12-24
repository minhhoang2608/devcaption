package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.ui.components.GradientPillButton
import io.github.minhhoang2608.devcaption.ui.nav.LocalShellBottomInset
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors

/**
 * Trực tiếp after the user refused the microphone (mockup MicPermission). [modifier] gives the
 * height: the content is centred in it and scrolls when a large font needs more.
 */
@Composable
internal fun MicPermissionScreen(onOpenSystemSettings: () -> Unit, modifier: Modifier = Modifier) {
  val scheme = MaterialTheme.colorScheme
  Column(
    modifier
      .fillMaxWidth()
      .testTag("live_mic_denied")
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 24.dp, vertical = 40.dp)
      .padding(bottom = LocalShellBottomInset.current),
    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      Modifier.size(104.dp)
        .gradientCircle(135f, scheme.primaryContainer, LocalDevCaptionColors.current.containerAlt),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        painterResource(R.drawable.ic_tab_live),
        contentDescription = null,
        modifier = Modifier.size(48.dp),
        tint = scheme.onPrimaryContainer,
      )
    }
    Text(
      stringResource(R.string.live_mic_title),
      style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 28.sp),
      color = scheme.onBackground,
      textAlign = TextAlign.Center,
      modifier = Modifier.semantics { heading() },
    )
    Text(
      stringResource(R.string.live_mic_body),
      style = MaterialTheme.typography.bodyMedium,
      color = scheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier.widthIn(max = 280.dp),
    )
    GradientPillButton(
      stringResource(R.string.live_open_system_settings),
      onClick = onOpenSystemSettings,
      modifier = Modifier.testTag("live_open_system_settings"),
    )
  }
}
