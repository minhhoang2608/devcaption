package io.github.minhhoang2608.devcaption.data.image

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class ImageScalingTest {
  @ParameterizedTest
  @CsvSource(
    "0,0,false",
    "1,0,false",
    "2,0,true",
    "3,180,false",
    "4,180,true",
    "5,270,true",
    "6,90,false",
    "7,90,true",
    "8,270,false",
    "99,0,false",
  )
  fun exifTransform(orientation: Int, rotation: Int, flip: Boolean) {
    assertEquals(ExifTransform(rotation, flip), ImageScaling.exifTransform(orientation))
  }

  @ParameterizedTest
  @CsvSource(
    "1,400,300",
    "2,400,300",
    "3,400,300",
    "4,400,300",
    "5,300,400",
    "6,300,400",
    "7,300,400",
    "8,300,400",
  )
  fun orientedSizeSwapsOnlyForFiveToEight(orientation: Int, w: Int, h: Int) {
    assertEquals(w to h, ImageScaling.orientedSize(400, 300, orientation))
  }

  @Test
  fun targetSizeCapsLongEdge() {
    assertEquals(2560 to 1920, ImageScaling.targetSize(4000, 3000))
    assertEquals(1920 to 2560, ImageScaling.targetSize(3000, 4000))
    assertEquals(2560 to 100, ImageScaling.targetSize(2560, 100))
    assertEquals(100 to 50, ImageScaling.targetSize(100, 50))
  }

  @Test
  fun targetSizeKeepsEdgesAtLeastOne() {
    assertEquals(2560 to 1, ImageScaling.targetSize(100000, 3))
  }

  @Test
  fun inSampleSizeNeverGoesBelowCap() {
    assertEquals(1, ImageScaling.inSampleSize(2560, 1000))
    assertEquals(1, ImageScaling.inSampleSize(4000, 3000))
    assertEquals(2, ImageScaling.inSampleSize(5120, 100))
    assertEquals(4, ImageScaling.inSampleSize(12000, 9000))
    for (long in listOf(2561, 5119, 5120, 10240, 20000, 100000)) {
      val s = ImageScaling.inSampleSize(long, 10)
      assertEquals(true, long / s >= 2560, "long=$long sample=$s")
    }
  }
}
