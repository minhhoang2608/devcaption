---
name: android-conventions
description: DevCaption Android code conventions – package layout, MVVM with StateFlow, manual DI container and the E2E switch, Compose and Material 3 rules, strings, Room, coroutines, Gradle and formatting. Load for any ticket that touches app/ code.
---

# Android conventions

## Stack (do not swap without a ticket)

Kotlin 2.x, Jetpack Compose + Material 3, minSdk 26, targetSdk 35, MVVM (ViewModel + `StateFlow`), manual DI, OkHttp (HTTP + WebSocket), kotlinx.serialization, Room (+ FTS4), DataStore, Android Keystore, ML Kit Translation, JUnit 5 + Turbine + MockWebServer. Versions live in `gradle/libs.versions.toml`. Formatting is Spotless with ktfmt (Google style).

## Package layout (`app/src/main/java/<namespace>/devcaption/`)

```
ui/        translate/ live/ glossary/ history/ settings/ process/ (ProcessTextActivity) theme/ components/ nav/
domain/    TranslateEngine, FallbackEngine, PromptBuilder, ProtectedSegments, Glossary, RateLimiter,
           UsageCounter, LiveSession, CaptionQueue, SpeechEngine  (plain Kotlin, no android.* imports)
data/      openrouter/ deepgram/ soniox/ mlkit/ db/ secure/ settings/ (DataStore) fake/ (Fake… implementations)
service/   LiveCaptionService
AppContainer.kt   manual DI: builds real or fake implementations
```

- `domain/` holds interfaces and pure logic. `data/` implements them. `ui/` only talks to ViewModels.
- Every engine and repository is an **interface** with a `Fake…` in `data/fake/` (in `src/main`, because the E2E build ships them).

## DI and the E2E switch

- `AppContainer` is created in `DevCaptionApp.onCreate()` and exposes lazily built singletons.
- `if (BuildConfig.E2E)` it wires the Fakes (see `testing-strategy` → E2E). That is the only place that checks the flag.
- ViewModels get dependencies through a `ViewModelProvider.Factory` built from the container (`viewModelFactory { initializer { … } }`).

## UI

- One screen = `XxxScreen(state, onEvent)` stateless composable + `XxxRoute` that collects `viewModel.state` with `collectAsStateWithLifecycle()`. Previews use the stateless one.
- One immutable `data class XxxUiState` per screen; one-off events through a `Channel`/`SharedFlow`, never stored in state.
- Bottom navigation has four tabs: Dịch · Trực tiếp · Lịch sử · Thuật ngữ. Cài đặt (gear) is the icon on the right of the top bar; Thống kê opens from Cài đặt (Navigation Compose).
- Colours, type and motion come from `ui/theme/` built from `docs/design/README.md` (blue gradient and pastel tokens, light and dark; Be Vietnam Pro for titles, system font for the rest). The theme follows the user setting Sáng / Tối / Tự động (default: system). Never hard-code a colour or a duration in a screen. Animate only translation, scale, rotation and alpha, and read animated values in `graphicsLayer {}` or `drawBehind {}`.
- Captions: Vietnamese 20sp, English 14sp by default, adjustable 16–32sp. Touch targets ≥ 48dp. Errors show as a thin bar, not a dialog.
- Every user-visible string goes in `res/values/strings.xml` in Vietnamese, copied exactly from the docs. No string literals in composables.
- Add `Modifier.testTag("…")` to everything an E2E flow touches; the root sets `testTagsAsResourceId = true`.
- Launcher icon and notification icon: copy the vector drawables from `docs/design/logo/android/`.

## Data

- Room entities match the tables in `docs/tech-stack.md`. Timestamps are `Long` epoch millis UTC. Export schemas to `app/schemas/`; every version bump has a `Migration` and a test.
- Settings in DataStore (Preferences). Secrets only through `KeyStore` (AES-GCM key in Android Keystore, ciphertext in DataStore).

## Coroutines

- Inject dispatchers and a `Clock`; never use `GlobalScope`. ViewModels use `viewModelScope`; the service owns a `SupervisorJob` scope cancelled in `onDestroy`.
- Network and DB work on `Dispatchers.IO` (injected). Audio capture runs in its own coroutine on a dedicated dispatcher.

## Misc

- No Hilt, no RxJava, no Retrofit, no Firebase, no analytics.
- Log with a small `Log` wrapper that is silent in release builds and never prints keys or full user text.
- Keep files under ~300 lines; split composables early.
