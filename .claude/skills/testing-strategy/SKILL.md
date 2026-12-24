---
name: testing-strategy
description: DevCaption test pyramid – JVM unit tests (JUnit 5, Turbine, MockWebServer, every external service faked), read-only golden fixtures in tests/golden run by ./gradlew goldenTest, Compose UI tests for logic-bearing UI, and E2E with Maestro on an Android emulator in CI using the E2E build with fake engines. Load when writing or judging tests.
---

# Testing strategy

| Level  | Tool                                         | Where                       | Runs in                | Covers                                                                                           |
| ------ | -------------------------------------------- | --------------------------- | ---------------------- | ------------------------------------------------------------------------------------------------ |
| Unit   | JUnit 5, Turbine, MockWebServer, kotlin-test | `app/src/test/`             | CI on every PR         | protected segments, prompt, glossary, rate limiter, fallback, caption queue, clients, ViewModels |
| Golden | `./gradlew goldenTest`                       | fixtures in `tests/golden/` | CI on every PR         | canonical translation-logic cases, human-owned                                                   |
| Room   | Robolectric + in-memory Room                 | `app/src/test/…/data/db/`   | CI on every PR         | DAOs, FTS search, migrations (`MigrationTestHelper`)                                             |
| E2E    | Maestro                                      | `.maestro/*.yaml`           | after merge into `dev` | main flows on an Android emulator, E2E build                                                     |

Every acceptance criterion maps to a test at the lowest level that can prove it. E2E is only for main user flows.

## Unit tests

- Domain code (`domain/`) is plain Kotlin with no Android imports, so it is tested on the JVM without Robolectric.
- **Inject time.** Everything that depends on time (`RateLimiter`, `UsageCounter`, `CaptionQueue`, timeouts, reconnect backoff) takes a `Clock`/`TimeSource` and a `CoroutineDispatcher`. Tests use `kotlinx-coroutines-test` (`runTest`, virtual time, `advanceTimeBy`) — never `Thread.sleep` or real delays.
- Flows and `StateFlow` are asserted with Turbine.
- **HTTP and WebSocket:** `OpenRouterClient`, `DeepgramSocket` and `SonioxSocket` take a base URL; tests point them at `MockWebServer` (including `withWebSocketUpgrade`). Recorded sample responses live in `app/src/test/resources/fixtures/` (OpenRouter: ok, 429, 5xx, empty choices, slow > 6 s; Deepgram: interim, final with speakers, close codes).
- **ML Kit** sits behind `OfflineTranslator`; tests use `FakeOfflineTranslator`. Never load a real model in tests.
- `KeyStore` is behind an interface; tests use an in-memory fake. Android Keystore itself is only exercised on a real device.

## Golden tests (`tests/golden/`, read-only for agents)

- Layout: `tests/golden/<domain>/<case>.json`. Domains: `protected-segments`, `glossary`, `prompt`, `rate-limit`, `usage-day`, `caption-queue`, `fallback`. Humans may add more.
- Case format: `{ "name": "...", "input": { ... }, "expected": { ... } }`. **`tests/golden/README.md` defines the exact input and expected shape per domain.** Your functions must accept those shapes, or the runner adapts them.
- The runner is a JUnit 5 `@TestFactory` in `app/src/test/…/golden/GoldenTest.kt`, tagged `golden`, that discovers every JSON file (path passed as the system property `golden.dir`) and calls the matching pure function. The `goldenTest` Gradle task runs only that tag; `testDebugUnitTest` excludes it. The scaffolding ticket creates both.
- Agents never create, edit or delete files there (hooks block it). If a golden case looks wrong, report `blocked` (`topic` code); the Tech Lead decides. Only humans add or change cases.

## E2E (Maestro on an Android emulator)

- Runs in `e2e.yml` after merges into `dev`, on the Linux runner (`reactivecircus/android-emulator-runner`, API 34, x86_64). Nobody needs Android Studio for it. The flows are split over three emulators that run at the same time (`scripts/factory/e2e-parts.py`), so every flow must start with `subflows/reset-state.yaml` and must not rely on another flow.
- The APK is built with `./gradlew assembleDebug -Pe2e=true`, which sets `BuildConfig.E2E = true`. The DI container then wires:
  - `FakeTranslateEngine`: deterministic Vietnamese output from `assets/e2e/translate.json`, keeps protected segments, and can be told to fail (to show the "offline" label).
  - `FakeSpeechEngine` instead of `DeepgramSocket` + `AudioRecord`: replays `assets/e2e/live-session.json` (interim and final lines, two speakers) on a timer. No microphone permission prompt in E2E.
  - `FakeOfflineTranslator` instead of ML Kit. Pre-filled fake API keys so the onboarding is skipped (one flow tests onboarding with an empty store).
- Main flows to cover over time: translate a text with a code block and see it unchanged; add a glossary term and see it applied; translation falls back to offline and shows the label; history search finds a past translation; start and stop a live session and see Vietnamese captions with two speaker colours; open the transcript in Lịch sử; share text into the app (`am start` with `ACTION_SEND`) and `PROCESS_TEXT`.
- Flows use `Modifier.testTag` (exposed with `testTagsAsResourceId = true`) or content descriptions, never coordinates. Screenshots are taken on failure. Artifacts are uploaded as `e2e-results`.

## Only on a real phone (`test:real-device`)

The microphone picking up a laptop speaker, real Deepgram accuracy and diarization, real OpenRouter quality and latency, the "DevCaption" entry in another app's text-selection menu, a one-hour session in the background with the screen off, battery use, Android Keystore. The Tester flags these and a human checks them on a debug APK built on demand.

## Rules

- Tests are deterministic: injected clock, no real network, no randomness without a seed.
- No test ever needs a real API key. Never put one in a test, fixture or log.
- A bug fix starts with a failing regression test.
- Never weaken or skip an existing test to get green. Never touch `tests/golden/`.
