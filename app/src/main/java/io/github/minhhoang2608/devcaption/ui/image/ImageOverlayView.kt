package io.github.minhhoang2608.devcaption.ui.image

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.image.overlay.OverlayLayout
import io.github.minhhoang2608.devcaption.domain.image.overlay.PlacedPiece
import kotlin.math.abs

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
  Box(
    modifier
      .fillMaxWidth()
      .aspectRatio(ratio)
      .clipToBounds()
      .onSizeChanged { view = it }
      .pointerInput(Unit) {
        detectZoomGestures(isZoomed = { zoom.scale > ZoomPan.MIN_SCALE }) { centroid, pan, factor ->
          val w = size.width.toFloat()
          val h = size.height.toFloat()
          zoom = zoom.zoomAt(factor, centroid.x, centroid.y, w, h).panBy(pan.x, pan.y, w, h)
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
        val measure = composeTextMeasure(measurer)
        val pieces = remember(content.plan, k) { OverlayLayout.place(content.plan, k, measure) }
        pieces.forEach { piece ->
          Piece(piece, k, density, piece.entry.blockIndex == selectedPiece, onPieceTap)
        }
      }
    }
  }
}

/**
 * Like `detectTransformGestures`, but one finger on a picture that is not zoomed is left to the
 * page: otherwise a tall screenshot fills the screen and nothing below it can be reached.
 */
private suspend fun PointerInputScope.detectZoomGestures(
  isZoomed: () -> Boolean,
  onGesture: (centroid: Offset, pan: Offset, zoom: Float) -> Unit,
) = awaitEachGesture {
  var zoom = 1f
  var pan = Offset.Zero
  var pastSlop = false
  awaitFirstDown(requireUnconsumed = false)
  do {
    val event = awaitPointerEvent()
    // A piece consumes the finger that lands on it, but that must not end a pinch across two
    // pieces.
    val canceled = event.changes.any { it.isConsumed && !it.changedToDownIgnoreConsumed() }
    if (!canceled && (isZoomed() || event.changes.count { it.pressed } >= 2)) {
      val zoomChange = event.calculateZoom()
      val panChange = event.calculatePan()
      if (!pastSlop) {
        zoom *= zoomChange
        pan += panChange
        val zoomMotion = abs(1 - zoom) * event.calculateCentroidSize(useCurrent = false)
        val slop = viewConfiguration.touchSlop
        pastSlop = zoomMotion > slop || pan.getDistance() > slop
      }
      if (pastSlop) {
        if (zoomChange != 1f || panChange != Offset.Zero) {
          onGesture(event.calculateCentroid(useCurrent = false), panChange, zoomChange)
        }
        event.changes.forEach { if (it.positionChanged()) it.consume() }
      }
    }
  } while (!canceled && event.changes.any { it.pressed })
}

@Composable
private fun Piece(
  piece: PlacedPiece,
  k: Float,
  density: Density,
  selected: Boolean,
  onTap: (Int) -> Unit,
) {
  val entry = piece.entry
  val box = piece.rect
  val primary = MaterialTheme.colorScheme.primary
  val fit = piece.fit
  Box(
    Modifier.offset { IntOffset((box.left * k).toInt(), (box.top * k).toInt()) }
      .size(with(density) { (box.width * k).toDp() }, with(density) { (box.height * k).toDp() })
      .then(if (piece.covered) Modifier.background(Color(entry.coverArgb)) else Modifier)
      .then(if (selected) Modifier.border(2.dp, primary) else Modifier)
      .clickable(
        onClickLabel = stringResource(R.string.image_piece_open),
        role = Role.Button,
        onClick = { onTap(entry.blockIndex) },
      )
      .testTag("image_piece_${entry.blockIndex}")
  ) {
    if (piece.covered && fit != null) {
      Text(
        fit.text,
        color = Color(entry.textArgb),
        style = pieceTextStyle(fit.sizeSp),
        modifier = Modifier.testTag("image_piece_text_${entry.blockIndex}"),
      )
    }
  }
}
