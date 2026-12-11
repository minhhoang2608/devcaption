# DevCaption

DevCaption is a personal Android app for Vietnamese software developers. It does two things:

- **IT text translation (EN↔VI).** Paste, share or select text in any app and get a translation that keeps code, commands, URLs, logs and identifiers byte for byte, applies your glossary, and reads the way Vietnamese engineers talk.
- **Live meeting captions (EN→VI).** During an English meeting the phone listens through its microphone, turns speech into English text, and shows Vietnamese captions per speaker. Each meeting is saved as a searchable transcript.

Single user, no login, no backend, free first. The app calls the services directly with API keys you type into **Cài đặt**; the keys are encrypted with Android Keystore (AES-GCM) and never leave the phone.

## Features

| Area             | What you get                                                                                                                                                                |
| ---------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Dịch (translate) | Two-way EN↔VI translation; code blocks, inline code, URLs, paths, commands, logs and error codes are masked before translation and restored unchanged; glossary terms kept. |
| Offline fallback | ML Kit on-device translation when OpenRouter is unavailable, over the daily cap, or when you choose offline only.                                                           |
| Thuật ngữ        | Glossary of IT terms: keep the English term or use your Vietnamese translation, with notes.                                                                                 |
| Anywhere         | "DevCaption" in the text-selection menu of other apps, and Share → DevCaption, with a floating result card.                                                                 |
| Lịch sử          | Translation history with search and favourites, and a list of past meetings.                                                                                                |
| Trực tiếp (live) | Start/stop live captions, per-speaker colours, rename speakers, pause while you speak, keeps running in the background, reconnects after a network drop.                    |
| Speech engines   | Deepgram for speech-to-text, with Soniox as an optional backup when Deepgram runs out of credit or rejects the key.                                                         |
| Transcript       | Review a meeting by speaker and time, search it, and export it as TXT or Markdown.                                                                                          |
| Cài đặt          | API keys (OpenRouter, Deepgram, optional Soniox) with a key check, model list in try order, caption size, daily cap, offline only, speech source, offline language pack.    |
| Thống kê         | Usage for the last 7 days: LLM calls, offline calls, Deepgram and Soniox minutes.                                                                                           |

The full scope, with acceptance criteria for features F-01 to F-19, is in [`docs/plan-chuc-nang-giao-dien.md`](docs/plan-chuc-nang-giao-dien.md) (Vietnamese).

## Services and limits

| Service                  | Used for                               | Key                      |
| ------------------------ | -------------------------------------- | ------------------------ |
| OpenRouter (free models) | IT-aware translation and live captions | Required for online mode |
| Deepgram                 | Live speech-to-text                    | Required for live mode   |
| Soniox                   | Backup speech-to-text                  | Optional                 |
| ML Kit (on device)       | Offline translation                    | None                     |

The app stays within the free tiers on purpose: at most 18 OpenRouter calls per minute, a daily cap counted by UTC date, and the ML Kit fallback when either is reached. There is no analytics, telemetry, Firebase or ads.

## Getting started

1. Install an APK: a signed build from [GitHub Releases](https://github.com/minhhoang2608/devcaption/releases), or a debug build from the **Debug APK** workflow (`scripts/download-latest-apk.ps1` runs it and downloads the APK).
2. Open **Cài đặt** and enter your OpenRouter and Deepgram keys (Soniox is optional). Tap **Kiểm tra** to check each key.
3. Optionally download the offline language pack in **Cài đặt** so translation works without a network.

## Build from source

Requirements: JDK 17 and the Android SDK (compileSdk 35, minSdk 26).

```sh
./gradlew spotlessCheck        # ktfmt (Google style); fix with ./gradlew spotlessApply
./gradlew lintDebug
./gradlew testDebugUnitTest    # unit and Compose tests (Robolectric), golden cases excluded
./gradlew goldenTest           # translation fixtures in tests/golden/
./gradlew assembleDebug        # debug APK
./gradlew assembleDebug -Pe2e=true   # E2E build with fake engines and no network
```

End-to-end flows live in [`.maestro/`](.maestro/) and run with [Maestro](https://maestro.mobile.dev/) against the E2E build.

Tech stack: Kotlin, Jetpack Compose, Material 3, Room, DataStore, OkHttp (HTTP and WebSocket), ML Kit. Architecture, the live captions pipeline and the Room tables are described in [`docs/tech-stack.md`](docs/tech-stack.md) (Vietnamese).

## Repository layout

```text
app/             The Android app (Kotlin, Jetpack Compose, Material 3)
gradle/          Version catalog (libs.versions.toml) and wrapper
.maestro/        E2E flows (Maestro), run against the E2E build
tests/golden/    Golden fixtures for translation logic
docs/            Requirements, tech stack and design (human-owned)
.claude/         Agent definitions, skills, hooks, settings
.github/         Workflows, factory limits, templates, rulesets
scripts/         Label setup, factory helpers, APK download script
```

## How the project is built

DevCaption is built by an AI software factory on GitHub Actions: BA, Tech Lead, Dev and Tester agents move tickets through labels, open pull requests into `dev`, review, merge and verify them. A human only does the checks that need a physical phone. See [`docs/ai-software-factory.md`](docs/ai-software-factory.md) and [`docs/factory-setup.md`](docs/factory-setup.md).

- `dev` is the integration branch; every pull request targets it.
- `main` holds releases. A release is a `dev` → `main` merge, a `v*` tag and an APK signed with the owner's own keystore, attached to a GitHub Release.

## License

Personal, non-commercial project. The repository has no license file.
