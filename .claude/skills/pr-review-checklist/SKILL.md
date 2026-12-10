---
name: pr-review-checklist
description: What the Tech Lead checks when reviewing a factory PR into dev – acceptance criteria coverage, tests, translation and live-caption rules, Room schema, API key security, scope – and how to write the verdict. Load in review mode.
---

# PR review checklist

Work through it in order. **Blocking** items mean `changes_requested`. Advisory items go in the body but don't block.

## 1. Ticket fit (blocking)

- [ ] PR body has `Refs #<n>` (not `Closes`), base `dev`, branch `feat|fix/<n>-…`.
- [ ] **Every acceptance criterion is implemented.** Map each AC to the code that implements it.
- [ ] **Every acceptance criterion is proven by a test** that asserts the actual behaviour (not just "renders"). Main user flows have a Maestro flow.
- [ ] Nothing out of scope: no unrelated refactors, no features that aren't in the ticket.

## 2. Correctness (blocking)

- [ ] **Protected segments:** code blocks, inline code, URLs, paths, commands, log lines and identifiers are masked before any engine (LLM and ML Kit) and restored byte for byte. A missing placeholder in the model output falls back, it never drops code (see `translation-logic`).
- [ ] Glossary: `keepEnglish` terms stay English, mapped terms use the user's translation, matching is whole-word and case-insensitive, longest term first.
- [ ] Limits: at most 18 OpenRouter calls per minute; `usage_day` counts by **UTC** date; the daily cap switches to offline and shows the label.
- [ ] Fallback: 429, quota exhausted, 5xx or more than 6 s → ML Kit for that request, labelled "offline"; the UI always shows which engine produced the text.
- [ ] Live captions: interim text never goes to the LLM; finals are batched for at most 3 s; the WebSocket reconnects after 1, 2, 4, 8 s and keeps the session and transcript (see `live-captions`).
- [ ] Error handling: no swallowed exceptions; user-visible failures have a Vietnamese message and a thin non-blocking bar, not a dialog.
- [ ] Coroutines: no `GlobalScope`, no blocking calls on `Dispatchers.Main`, cancellation respected, `AudioRecord` released.

## 3. Data and schema (blocking)

- [ ] Room changes bump the database version, add a `Migration` and its test, and export the schema JSON. Never edit a migration already on `dev`.
- [ ] Timestamps are epoch millis UTC. FTS tables stay in sync with their content tables.

## 4. Security and privacy (blocking)

- [ ] No secrets, tokens, keys, keystores or `.env` files. API keys only through `KeyStore` (Android Keystore AES-GCM); never in `BuildConfig`, resources, logs, crash text, analytics or tests.
- [ ] No new network destinations beyond OpenRouter and Deepgram (and Soniox when a ticket adds it). No analytics or telemetry.
- [ ] Manifest: only the permissions in `docs/tech-stack.md`; the foreground service declares `foregroundServiceType="microphone"`.
- [ ] "Chỉ dùng offline" really sends nothing to the network.
- [ ] Tests fake external services. No real network calls in tests.
- [ ] No edits to `docs/`, `tests/golden/`, `.github/workflows/` or `.claude/`.
- [ ] No AI attribution: no `Co-Authored-By:` in commits, no "Generated with Claude Code" in the PR description.

## 5. Quality (advisory unless severe)

- Follows `android-conventions`: package layout, state hoisting, one `UiState` per screen, interfaces + Fakes for engines.
- Strings in `strings.xml` and matching the docs; touch targets ≥ 48dp; captions readable (20sp default).
- No dead code, debug logs, or TODOs without a linked issue.
- Real-device checks listed in the PR when the microphone, background service or text-selection menu is touched.

## Writing the verdict

- `approve`: one short paragraph on what was checked, then any advisory notes.
- `changes_requested`: a numbered list. Each item has `path:line`, the problem, and what done looks like. Re-check the previous round's items first, and say which are resolved. Don't add new nitpicks in later rounds unless they're bugs.
- `ask_ba`: only for a product question (flow, docs, design, UI/UX, copy). State the exact question and the options; the BA decides. Decide every code question yourself.
