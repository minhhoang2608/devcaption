---
name: writing-tickets
description: Ticket templates (BA feature ticket and Tech Lead sub-ticket), acceptance-criteria style, sizing rules, labels and dependency syntax for DevCaption issues. Load when creating, rewriting, splitting or triaging tickets (BA, Tech Lead triage, Tester bugs).
---

# Writing tickets

Tickets come in two levels:

| Level          | Written by         | Content                                                                                       | Labels                                                          | Assigned?                                        |
| -------------- | ------------------ | --------------------------------------------------------------------------------------------- | --------------------------------------------------------------- | ------------------------------------------------ |
| **Feature**    | BA                 | What the user can do: user-facing, end-to-end acceptance criteria. No implementation details. | `type:feature`, `priority:*`, `status:triage` (**no `area:*`**) | No. Triage turns it into a parent (`type:epic`)  |
| **Sub-ticket** | Tech Lead (triage) | One PR of technical work in one code area, with technical acceptance criteria                 | `type:feature` / `type:chore`, `priority:*`, `area:*`           | Yes, queued on any Dev (all three are fullstack) |

Bugs filed by the Tester are single tickets. Triage adds `area:*` and marks them ready, or splits them when they are bigger than one PR.

## Feature ticket template (BA)

```markdown
## Goal

As a <user>, I can <do something> so that <value>.

## Scope

**In scope**

- ...
  **Out of scope**
- ...
  **Source:** docs/plan-chuc-nang-giao-dien.md § <section>

## Acceptance criteria

- [ ] AC1: Given <state>, when <user action>, then <what the user sees or what is saved>.
- [ ] AC2: ...

## Dependencies

Depends on #<n> <!-- feature-level only, e.g. live captions need API keys in Settings -->

## Notes

<Real-device checks (microphone, background, text-selection menu), golden cases that apply, open questions.>
```

## Sub-ticket template (Tech Lead)

```markdown
Parent: #<feature>

## Goal

<The technical outcome of this PR in one or two sentences.>

## Scope

**In scope** (files/modules)

- ...
  **Out of scope**
- ...

## Acceptance criteria

- [ ] AC1: <technical, testable: function/endpoint/screen behaviour with concrete values> (covers feature AC2)
- [ ] AC2: ...

## Dependencies

Depends on #<n>

## Technical notes

<Interfaces and Fakes, Room tables/fields and migration, service contract excerpts, test data, E2E fixture needs, real-device checks.>
```

Title: imperative and specific, with no area prefix. For example: "Mask code blocks, URLs and commands before translation and restore them after".

## Splitting a feature (Tech Lead)

- Label by code area: `area:core` (domain, data, clients, service), `area:ui` (Compose, ViewModels, strings), `area:infra` (build, tooling, E2E mode). Use **both** `area:ui` and `area:core` on one sub-ticket when the parts are too small or too coupled to split. All three Devs are fullstack, so areas never decide who gets a ticket.
- Within a feature, split by layer: interface + Fake → pure logic + tests → persistence → real client → screen → wiring and Maestro flow.
- Map every feature acceptance criterion to at least one sub-ticket ("covers feature AC2"). Nothing may fall between the cracks.
- Order with `Depends on #N`: foundation → interfaces and schema → screens.
- **Interface-first for parallel work:** the interface ticket defines the Kotlin interface (for example `TranslateEngine`, `SpeechEngine`, `GlossaryRepository`) and a `Fake…` that returns fixture data. The UI ticket and the real-implementation ticket both depend on it and not on each other. A wiring ticket ("Use the real <engine> in <screen>", `Depends on` both) is only needed when the switch is more than a one-line DI change; it also checks that the Fake's fixtures match what the real class returns for the same input.
- Quote the parts of the `service-contracts` skill (OpenRouter request/response, Deepgram messages, error codes) the ticket needs, so the Dev does not have to guess.

## Acceptance criteria rules

- Every criterion is **testable** and maps to at least one automated test (unit, golden or Maestro), or is explicitly marked _(real device)_.
- Use concrete values. Write "Given the text ``The pipeline fails when `npm ci` runs``, when it is translated EN→VI, then the result still contains `` `npm ci` `` byte for byte", not "keeps code".
- Cover the error and empty paths named in the docs, for example: OpenRouter returns 429 or takes more than 6 s → the sentence is translated by ML Kit and labelled "offline".
- Quote Vietnamese UI strings exactly as in the docs.
- 3–7 criteria. More than that means the ticket is too big.

## Sizing (sub-tickets)

- One PR, about one day of agent work, **≤ ~400 changed lines** excluding generated and lock files.
- Foundation (app shells, CI commands, test runners) is `type:chore` + `area:infra`, done first.

## Labels

- Exactly one `type:*` and exactly one `priority:*`. p0 blocks everything; p1 is a core v1 flow; p2 normal; p3 nice to have. Sub-tickets inherit the parent's priority unless they block others (then raise it).
- `area:*` is set by the **Tech Lead**, never by BA.
- New tickets start at `status:triage` (BA). Sub-tickets are created without status, and the workflow sets `status:ready`. Agents never add `agent:*` or `needs-human`.

## Dependencies

One per line, exactly `Depends on #N`. Scripts parse this and only assign a ticket once every dependency is merged into `dev` (`status:testing`, `status:done` or closed).
