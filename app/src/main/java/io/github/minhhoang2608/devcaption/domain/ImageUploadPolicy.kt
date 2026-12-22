package io.github.minhhoang2608.devcaption.domain

/** Decides whether an image may leave the phone for the vision AI. */
object ImageUploadPolicy {
  fun canSend(settings: AppSettings, offlineOnly: Boolean, engineIsMlKit: Boolean): Boolean =
    settings.visionAiConsent == VisionAiConsent.ALLOWED && !offlineOnly && !engineIsMlKit
}
