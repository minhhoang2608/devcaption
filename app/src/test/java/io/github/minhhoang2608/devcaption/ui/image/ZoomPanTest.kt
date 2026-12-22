package io.github.minhhoang2608.devcaption.ui.image

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ZoomPanTest {
  private val w = 1000f
  private val h = 600f

  @Test
  fun scaleIsClampedToRange() {
    assertEquals(5f, ZoomPan().zoomAt(100f, 500f, 300f, w, h).scale)
    assertEquals(1f, ZoomPan().zoomAt(0.1f, 500f, 300f, w, h).scale)
  }

  @Test
  fun zoomKeepsFocalPointFixed() {
    val fx = 700f
    val fy = 200f
    val z = ZoomPan().zoomAt(2f, fx, fy, w, h)
    // Content point under the focal point before: (fx, fy) at scale 1.
    val sx = (fx - w / 2f - z.offsetX) / z.scale + w / 2f
    val sy = (fy - h / 2f - z.offsetY) / z.scale + h / 2f
    assertEquals(fx, sx, 0.01f)
    assertEquals(fy, sy, 0.01f)
    val z2 = z.zoomAt(1.5f, 300f, 400f, w, h)
    val cx = (300f - w / 2f - z2.offsetX) / z2.scale + w / 2f
    val cy = (400f - h / 2f - z2.offsetY) / z2.scale + h / 2f
    val ox = (300f - w / 2f - z.offsetX) / z.scale + w / 2f
    val oy = (400f - h / 2f - z.offsetY) / z.scale + h / 2f
    assertEquals(ox, cx, 0.01f)
    assertEquals(oy, cy, 0.01f)
  }

  @Test
  fun panIsClampedAtEdges() {
    val z = ZoomPan().zoomAt(2f, w / 2f, h / 2f, w, h).panBy(10_000f, -10_000f, w, h)
    assertEquals(w / 2f, z.offsetX, 0.01f)
    assertEquals(-h / 2f, z.offsetY, 0.01f)
  }

  @Test
  fun panAtScaleOneDoesNothing() {
    val z = ZoomPan().panBy(50f, 50f, w, h)
    assertEquals(0f, z.offsetX)
    assertEquals(0f, z.offsetY)
  }

  @Test
  fun zoomOutToOneResetsOffset() {
    val z =
      ZoomPan().zoomAt(3f, 900f, 100f, w, h).panBy(-200f, 80f, w, h).zoomAt(0.01f, 900f, 100f, w, h)
    assertEquals(ZoomPan(1f, 0f, 0f), z)
  }
}
