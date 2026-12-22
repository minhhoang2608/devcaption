package io.github.minhhoang2608.devcaption.ui.image

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.domain.image.overlay.OverlayEntry

/** The picture with every translated piece drawn over its original box; zoom, pan, tap a piece. */
@Composable
fun ImageOverlayView(
  content: OverlayContent,
  selectedPiece: Int?,
  onPieceTap: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  var view by remember { mutableStateOf(IntSize.Zero) }
  var zoom by remember { mutableStateOf(ZoomPan()) }
  val density = LocalDensity.current
  val measurer = rememberTextMeasurer()
  val ratio = content.width.toFloat() / content.height.toFloat()
  Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Box(
      Modifier.fillMaxWidth()
        .aspectRatio(ratio)
        .clipToBounds()
        .onSizeChanged { view = it }
        .pointerInput(Unit) {
          detectTransformGestures { centroid, pan, gestureZoom, _ ->
            val w = size.width.toFloat()
            val h = size.height.toFloat()
            zoom = zoom.zoomAt(gestureZoom, centroid.x, centroid.y, w, h).panBy(pan.x, pan.y, w, h)
          }
        }
        .testTag("image_overlay")
    ) {
      Box(
        Modifier.matchParentSize().graphicsLayer {
          scaleX = zoom.scale
          scaleY = zoom.scale
          translationX = zoom.offsetX
          translationY = zoom.offsetY
        }
      ) {
        val picture = content.image
        if (picture != null) {
          Image(
            picture,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.matchParentSize(),
          )
        } else {
          Box(Modifier.matchParentSize().background(Color(content.fallbackArgb)))
        }
        if (view.width > 0) {
          val k = view.width.toFloat() / content.width
          content.plan.entries.forEach { entry ->
            Piece(entry, k, density, measurer, entry.blockIndex == selectedPiece, onPieceTap)
          }
        }
      }
    }
    content.plan.entries.firstOrNull { it.blockIndex == selectedPiece }?.let { PiecePair(it) }
  }
}

@Composable
private fun Piece(
  entry: OverlayEntry,
  k: Float,
  density: Density,
  measurer: TextMeasurer,
  selected: Boolean,
  onTap: (Int) -> Unit,
) {
  val box = entry.box
  val primary = MaterialTheme.colorScheme.primary
  val fit = remember(entry, k) { screenFit(entry, k, composeTextMeasure(measurer)) }
  Box(
    Modifier.offset { IntOffset((box.left * k).toInt(), (box.top * k).toInt()) }
      .size(with(density) { (box.width * k).toDp() }, with(density) { (box.height * k).toDp() })
      .background(Color(entry.coverArgb))
      .then(if (selected) Modifier.border(2.dp, primary) else Modifier)
      .clickable { onTap(entry.blockIndex) }
      .testTag("image_piece_${entry.blockIndex}")
  ) {
    Text(
      fit.text,
      color = Color(entry.textArgb),
      style = pieceTextStyle(fit.sizeSp),
      modifier = Modifier.testTag("image_piece_text_${entry.blockIndex}"),
    )
  }
}

@Composable
private fun PiecePair(entry: OverlayEntry) {
  Column(
    Modifier.fillMaxWidth()
      .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
      .padding(12.dp)
      .testTag("image_piece_pair"),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Text(
      entry.translation,
      fontSize = 14.sp,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.testTag("image_piece_translation"),
    )
    Text(
      entry.original,
      fontSize = 12.sp,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.testTag("image_piece_original"),
    )
  }
}
