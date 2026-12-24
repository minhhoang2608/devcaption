package io.github.minhhoang2608.devcaption.ui.theme

import android.graphics.Paint as FrameworkPaint
import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp

/** Mockup shadow of the floating bars: `0 4px 12px rgba(16,50,130,.24)` (the "Thêm" button). */
object FloatingShadowTokens {
  val OffsetY = 4.dp
  val Blur = 12.dp
  val Color = Color(0x3D103282)
}

/** Draws the CSS-style floating shadow behind the content, without clipping or changing layout. */
fun Modifier.floatingShadow(shape: Shape): Modifier =
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
    shadow(
      6.dp,
      shape,
      clip = false,
      ambientColor = FloatingShadowTokens.Color,
      spotColor = FloatingShadowTokens.Color,
    )
  } else {
    drawBehind {
      val outline = shape.createOutline(size, layoutDirection, this)
      val paint = Paint().apply { color = Color.Transparent.copy(alpha = 1f) }
      val fw: FrameworkPaint = paint.asFrameworkPaint()
      fw.color = FloatingShadowTokens.Color.copy(alpha = 1f).toArgb()
      fw.setShadowLayer(
        FloatingShadowTokens.Blur.toPx() / 2f,
        0f,
        FloatingShadowTokens.OffsetY.toPx(),
        FloatingShadowTokens.Color.toArgb(),
      )
      drawIntoCanvas { canvas ->
        when (outline) {
          is Outline.Rounded ->
            canvas.drawRoundRect(
              outline.roundRect.left,
              outline.roundRect.top,
              outline.roundRect.right,
              outline.roundRect.bottom,
              outline.roundRect.topLeftCornerRadius.x,
              outline.roundRect.topLeftCornerRadius.y,
              paint,
            )
          is Outline.Rectangle -> canvas.drawRect(outline.rect, paint)
          is Outline.Generic -> canvas.drawPath(outline.path, paint)
        }
      }
    }
  }
