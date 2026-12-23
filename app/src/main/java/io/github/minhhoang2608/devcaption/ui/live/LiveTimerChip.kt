package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.minhhoang2608.devcaption.ui.nav.TopBarChip

@Composable
fun LiveTimerChip(label: String, modifier: Modifier = Modifier) {
  TopBarChip(label, "live_timer", modifier)
}
