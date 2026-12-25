package io.github.minhhoang2608.devcaption.domain

/**
 * Whether a call to [model] uses a slot of the per-minute limiter. With the "Giới hạn 18 lượt/phút"
 * switch on every model does; with it off only the free (`:free`) models do, a paid model is not
 * limited.
 */
fun takesSlot(model: String, perMinuteLimit: Boolean): Boolean =
  perMinuteLimit || model.endsWith(":free")
