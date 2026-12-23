package io.github.minhhoang2608.devcaption.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun TopBarChip(label: String, testTag: String, modifier: Modifier = Modifier) {
  Text(
    text = label,
    color = MaterialTheme.colorScheme.onPrimaryContainer,
    fontSize = 12.sp,
    fontWeight = FontWeight.Bold,
    modifier =
      modifier
        .testTag(testTag)
        .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(99.dp))
        .padding(horizontal = 10.dp, vertical = 4.dp),
  )
}
