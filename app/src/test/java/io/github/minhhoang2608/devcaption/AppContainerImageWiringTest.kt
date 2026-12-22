package io.github.minhhoang2608.devcaption

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.data.fake.FakeImageSource
import io.github.minhhoang2608.devcaption.data.fake.FakeImageTranslator
import io.github.minhhoang2608.devcaption.data.fake.FakeTextRecognizer
import io.github.minhhoang2608.devcaption.data.image.AndroidImageSource
import io.github.minhhoang2608.devcaption.data.image.LazyTextRecognizer
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslatorImpl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppContainerImageWiringTest {
  private val context: Context = ApplicationProvider.getApplicationContext()

  @Test
  fun realContainer_wiresTheRealImagePipeline() {
    val c = AppContainer(context, isE2E = false)
    assertTrue(c.imageSource is AndroidImageSource)
    assertTrue(c.textRecognizer is LazyTextRecognizer)
    assertTrue(c.imageTranslator is ImageTranslatorImpl)
    assertNull(c.e2eImageFixtureUri)
  }

  @Test
  fun e2eContainer_keepsTheFakes() {
    val c = AppContainer(context, isE2E = true)
    assertTrue(c.imageSource is FakeImageSource)
    assertTrue(c.textRecognizer is FakeTextRecognizer)
    assertTrue(c.imageTranslator is FakeImageTranslator)
    assertNotNull(c.e2eImageFixtureUri)
    assertEquals("e2e://image/fixture", c.e2eImageFixtureUri)
  }
}
