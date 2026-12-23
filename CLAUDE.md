# DevCaption – rules for every agent

DevCaption is a personal Android app for a Vietnamese software developer. It does two things:

1. **IT text translation** (EN↔VI): paste, share or select text in any app ("DevCaption" in the text-selection menu) and get a translation that keeps code, commands, URLs, logs and identifiers byte for byte, applies the user's glossary, and reads like Vietnamese engineers talk.
2. **Live captions**: during an English meeting the phone listens through its microphone, Deepgram (or Soniox as the backup when Deepgram is out of credit) turns speech into English text, and an LLM (OpenRouter free models, with ML Kit offline as the fallback) shows Vietnamese captions per speaker, saved as a searchable transcript.

Single user, **no login, no backend, non-commercial, free first**. The app calls OpenRouter, Deepgram, Soniox (backup speech engine) and ML Kit directly with API keys the user types into Cài đặt; the keys are stored with Android Keystore.

The project is built by an AI software factory. Read the source documents before you plan anything:

| Document                           | Content                                                                                 |
| ---------------------------------- | --------------------------------------------------------------------------------------- |
| `docs/plan-chuc-nang-giao-dien.md` | Scope, features F-01…F-29 with acceptance criteria, screens, milestones (Vietnamese)    |
| `docs/tech-stack.md`               | Architecture, live flow, IT prompt, Room tables, permissions, costs, risks (Vietnamese) |
| `docs/ai-software-factory.md`      | How the factory works (Vietnamese)                                                      |
| `docs/factory-setup.md`            | Human setup checklist                                                                   |
| `docs/design/`                     | Screens, design tokens and the logo (`docs/design/logo/`)                               |

`docs/` is **human-owned input**. Agents read it and never edit it. Never invent branding, colours or copy on your own: if a UI ticket depends on a visual detail that isn't in `docs/design/`, report `blocked` with `"topic": "product"`, and the BA decides it (see Decisions).

## Repository layout

```text
app/             The Android app (Kotlin, Jetpack Compose, Material 3) – created by factory tickets
gradle/          Version catalog (libs.versions.toml) and wrapper
.maestro/        E2E flows (Maestro), run against the E2E build
tests/golden/    Golden fixtures for translation logic – READ-ONLY for agents
docs/            Human-owned requirements and design – READ-ONLY for agents
.claude/         Agent definitions, skills, hooks, settings
.github/         Workflows, factory limits (factory.env), templates, rulesets
scripts/         setup-labels.sh, factory/*.sh (workflow helpers), download-latest-apk.ps1
```

The app is created by factory tickets, not by hand. It must expose these Gradle tasks, because CI calls them (JDK 17):

- `./gradlew spotlessCheck` (ktfmt, Google style), `lintDebug`, `testDebugUnitTest` (excludes golden), `goldenTest` (runs `tests/golden/`), `assembleDebug`.
- `./gradlew assembleDebug -Pe2e=true` builds the E2E APK (`BuildConfig.E2E`, fake engines, no network). Maestro flows live in `.maestro/`.

## Branches

- `dev`: default and integration branch. Every PR targets `dev`. The Tester tests only `dev`.
- `main`: releases, **human-only**. Agents never push to `main`, open PRs into it, or merge into it.
- Work branches: `feat/<issue>-<slug>` and `fix/<issue>-<slug>`, for example `feat/12-protected-segments`. The issue number in the branch name is how workflows link a PR to its ticket.
- Never push to `dev` directly. Rewrite history only on your own work branch, and only with `git push --force-with-lease`.
- PR bodies use `Refs #<issue>`, **never** `Closes`/`Fixes`, because tickets are closed after verification on `dev`.

## Label state machine

Each issue carries **exactly one** `status:*` label. Workflow scripts (`scripts/factory/`) move tickets between statuses. **Agents do not add or remove `status:*`, `agent:*` or `needs-human` labels themselves.** They report what happened in `.factory/result.json` (see the `factory-protocol` skill).

```text
BA feature (user-facing, no area) ── status:triage
        │ Tech Lead triage splits it by code area
        ├─► parent feature: type:epic, no status, never assigned
        └─► sub-tickets (area:ui / area:core / area:infra / ui+core) ── status:ready
                 │ (agent:dev-1 / dev-2 / dev-3 assigned – all fullstack)
                 ▼
           status:in-progress → status:review ⇄ status:changes-requested / status:needs-rebase
                 │ merge into dev
                 ▼
           status:testing → status:done (closed by Tester)   ── fail → new type:bug (status:triage)
All sub-tickets closed → the BA verifies the parent feature end to end → closed (status:done)
```

| Label                                         | Meaning                                                                                                                                                                                    |
| --------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `status:triage`                               | New ticket, waiting for Tech Lead                                                                                                                                                          |
| `status:ready`                                | Triaged. Without an `agent:*` label it waits for assignment; with one it is queued for that Dev                                                                                            |
| `status:in-progress`                          | A Dev is working on it                                                                                                                                                                     |
| `status:review`                               | PR open, waiting for Tech Lead review                                                                                                                                                      |
| `status:changes-requested`                    | Tech Lead (or CI) asked for changes                                                                                                                                                        |
| `status:needs-rebase`                         | PR conflicts with `dev`                                                                                                                                                                    |
| `status:testing`                              | Merged into `dev`, waiting for Tester                                                                                                                                                      |
| `status:done`                                 | Verified on `dev`, closed                                                                                                                                                                  |
| `agent:dev-1` / `agent:dev-2` / `agent:dev-3` | Which Dev holds the ticket. **All three are fullstack and interchangeable**                                                                                                                |
| `claude-duet`                                 | Kept for Claude Duet, which the owner runs outside GitHub Actions. Devs take it only when they run out of other tickets                                                                    |
| `agent:claude-duet`                           | Claude Duet has taken the ticket: no Dev run starts for it, but its PR gets the normal CI, Tech Lead review and Tester. Claude Duet sets its own `agent:claude-duet` and `status:*` labels |
| `needs-human`                                 | Only on the Real-device checklist (phone-only checks). Never used for stuck tickets: those get a Tech Lead or BA decision                                                                  |
| `test:real-device`                            | Needs a check on a physical phone (paired with `needs-human`)                                                                                                                              |
| `type:feature` / `type:bug` / `type:chore`    | Ticket type                                                                                                                                                                                |
| `type:epic`                                   | Parent feature split into sub-tickets by the Tech Lead. Never assigned; verified end to end when all sub-tickets are closed                                                                |
| `priority:p0`…`priority:p3`                   | p0 is highest                                                                                                                                                                              |
| `area:ui` / `area:core` / `area:infra`        | Code area, set by the **Tech Lead** (BA features have none). Sizes tickets and keeps parallel work off the same module; any Dev can take any area                                          |

## Engineering rules

- **Code survives translation.** Code blocks, inline code, URLs, paths, commands, logs, error codes and identifiers are masked before any engine and restored byte for byte. See the `translation-logic` skill.
- **Interface first.** Every engine and repository is a Kotlin interface with a `Fake…` implementation; UI work builds against the Fake. See `android-conventions`.
- **No backend, no secrets in the build.** API keys come from the user at runtime and live only in `KeyStore` (Android Keystore AES-GCM). Never put a key in `BuildConfig`, resources, logs, tests or the repo. Never read, print or commit `.env` files, keystores or tokens.
- **Free first.** No paid service, analytics, telemetry, Firebase or ads. Usage limits (18 OpenRouter calls per minute, daily cap counted by UTC date) and the offline fallback are product features, not optimisations.
- **Every change ships with tests.** Unit tests for logic (services faked, `MockWebServer` for HTTP/WebSocket, virtual time), Room migration tests, and a Maestro flow for any new main user flow. See `testing-strategy`.
- **`tests/golden/` is read-only for agents.** If a golden case looks wrong, stop and report `blocked` (the Tech Lead decides). Never change the fixture to make code pass.
- Keep each PR to one ticket. Make no drive-by refactors. Follow the existing style.
- **Formatting:** Kotlin and Gradle files by Spotless (ktfmt); CI fails on `./gradlew spotlessCheck`, so run `./gradlew spotlessApply` before pushing. Factory files (YAML, JSON, Markdown outside `docs/`, hooks) by Prettier (`npm ci` at the repo root, `npm run format`).
- Write tickets, PRs, commits, code and comments in English. User-facing UI strings are Vietnamese and live in `res/values/strings.xml`.
- Use Conventional Commit messages that mention the issue, for example `feat(core): mask code blocks before translation (#12)`.
- **No AI attribution, anywhere.** Commit messages must not contain a `Co-Authored-By:` trailer, and PR descriptions and comments must not contain "Generated with Claude Code" (or similar). A hook blocks both, and CI fails the PR if a commit or the PR description has one.

## Definition of Done (a ticket can only reach `status:done` if)

1. Every acceptance criterion in the issue is implemented and checked off in the PR.
2. Format, lint, unit and golden tests and the debug build pass in CI (`ci-gate` is green).
3. New or changed behaviour has tests. Main user flows have a Maestro flow.
4. Tech Lead set `tech-lead-review` to green and merged into `dev`.
5. Tester verified the acceptance criteria on `dev`. Anything that only a physical phone can verify is flagged `test:real-device` for a human.
6. There are no secrets, no TODOs without a linked issue, and no edits to `docs/` or `tests/golden/`.

## Decisions (no human in the loop)

The factory never waits for the owner. The only thing a human does is the phone-only checks on the **Real-device checklist** (`test:real-device` + `needs-human`): the microphone through a laptop speaker, real Deepgram/OpenRouter quality, the text-selection menu in another app, an hour in the background.

Everything else that blocks a ticket is decided by an agent (`decide.yml`), and the decision is posted on the ticket as `Decision (Tech Lead|BA)`. The owner reads the decisions in the daily report. Report `"outcome": "blocked"` with the exact question, the options and a `topic`:

- `"topic": "code"` → the **Tech Lead** decides: architecture, libraries, tests, a golden case that looks wrong, CI, limits, a change that would need secrets, paid services, a signing keystore or `.github/workflows/` edits (it picks a workaround or closes the ticket).
- `"topic": "product"` → the **BA** decides: flow, scope, docs gaps or conflicts with `docs/`, design, UI/UX, Vietnamese copy.

Workflows also ask the Tech Lead automatically when a limit in `.github/factory.env` is exceeded (review rounds, CI-fix attempts, rebase attempts, repeated agent failures); every decision resets those counters. Follow any `Decision (...)` comment on your ticket: it overrides older instructions, and the decided values (copy, flow) count as if they were in `docs/`. A Claude **usage-limit** error is not a failure: the run counts as paused and resumes after the limit resets.
