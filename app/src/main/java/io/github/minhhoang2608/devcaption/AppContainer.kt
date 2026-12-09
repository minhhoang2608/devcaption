package io.github.minhhoang2608.devcaption

import io.github.minhhoang2608.devcaption.data.RealEngines
import io.github.minhhoang2608.devcaption.data.fake.FakeEngines
import io.github.minhhoang2608.devcaption.domain.Engines

/** Manual DI container. The only place that reads the E2E flag. */
class AppContainer(private val isE2E: Boolean) {
  val engines: Engines by lazy { if (isE2E) FakeEngines else RealEngines }
}
