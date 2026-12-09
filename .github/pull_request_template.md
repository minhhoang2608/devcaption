<!-- Title: Conventional Commit style, e.g. "feat(core): keep code blocks out of the translation prompt (#12)". Base branch: dev. -->

Refs #<!-- issue number. Use "Refs", NOT "Closes"/"Fixes": the Tester closes the ticket after verifying it on dev. -->

## Summary

<!-- What changed and why, in 2–5 bullets. -->

## Acceptance criteria

<!-- Copy every AC from the ticket; tick it and name the test that proves it. -->

- [ ] AC1 — covered by `path/to/test`

## Tests

- [ ] Unit tests added/updated (Deepgram / OpenRouter / ML Kit faked, MockWebServer for HTTP and WebSocket)
- [ ] Golden tests still pass (`./gradlew goldenTest`)
- [ ] Maestro flow added/updated (for main user flows, E2E mode)
- [ ] `./gradlew spotlessCheck lintDebug testDebugUnitTest` passes locally

## Checklist

- [ ] Code, logs, URLs, commands and identifiers survive translation unchanged (protected segments)
- [ ] New Room tables/fields come with a migration and a migration test
- [ ] API keys only through `KeyStore` (Android Keystore); never logged, never in BuildConfig
- [ ] No secrets, no `.env`, no edits to `docs/`, `tests/golden/` or `.github/workflows/`
- [ ] Real-device checks needed (microphone / background service / text-selection menu): <!-- list or "none" -->

## Risks / notes for review
