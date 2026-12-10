package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.InMemorySpeakerDirectory
import io.github.minhhoang2608.devcaption.domain.SpeakerDirectory
import io.github.minhhoang2608.devcaption.domain.SpeakerInfo
import io.github.minhhoang2608.devcaption.domain.SpeakerLabels

/** Preset with speakers 0 and 1, both unnamed and not "Tôi". [reset] returns to the preset. */
class FakeSpeakerDirectory(labels: SpeakerLabels) :
  SpeakerDirectory by InMemorySpeakerDirectory(
    labels,
    mapOf(0 to SpeakerInfo(), 1 to SpeakerInfo()),
  )
