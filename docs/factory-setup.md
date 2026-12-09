# DevCaption – AI software factory: setup and operations

This is the **human** checklist. The process itself is described in `docs/ai-software-factory.md`, and the agent rules in `CLAUDE.md`.

## How it fits together

```text
docs/ push ─► BA: feature tickets ─► Tech Lead triage: split each feature into ui / core / infra sub-tickets
                (user-facing, no area)        (interface + Fake first; feature becomes a parent; sub-tickets → status:ready)
                                                             │
              (continuous, + 30-min sweep) Tech Lead assign ─► queue of dev-1 / dev-2 / dev-3 (all fullstack) ─► PR ─► CI (ci-gate)
                                                                                                                    │
          Tester ◄── merge (status:testing) ◄── Tech Lead review (commit status tech-lead-review)
            │  sub-ticket verified → closed;          │ changes / CI red / conflict
            │  all sub-tickets closed → BA verifies    └──────────────► Dev
            │  the parent feature end to end → closed
            └─ bug (status:triage)
```

- **Identity and auth:** every agent runs through `anthropics/claude-code-action@v1`, authenticated with your **Claude Pro** subscription (`CLAUDE_CODE_OAUTH_TOKEN`, no API key). Claude acts on GitHub as the Claude GitHub App.
- **Hand-offs:** state changes (labels, commit status, merge, closing) are made by workflow scripts with `GITHUB_TOKEN`, and each script dispatches the next workflow. Dev pushes and PRs use the Claude App token, so they start CI by themselves. A resume sweep every 30 minutes catches anything that was missed.
- **Limits:** `.github/factory.env`.
- **The app's own API keys (OpenRouter, Deepgram) never go to GitHub.** CI and E2E use fakes; you type the real keys into the app on your phone.

## One-time setup

### 1. GitHub plan and repository settings

- [ ] **Rulesets on a private repo need GitHub Pro, Team or Enterprise.** On Free the factory still works (scripts only merge after green CI and an approving review), but nothing stops a manual merge. A public repo gets rulesets and unlimited Actions minutes for free; the repo holds no secrets, so public is an option.
- [ ] Create the `dev` branch from `main` and set Settings → General → **Default branch = `dev`**.
- [ ] Settings → General → Pull Requests: enable **Allow squash merging** and **Automatically delete head branches**.
- [ ] Settings → Actions → General:
  - Actions permissions: _Allow all actions_, or _Allow select actions_ with `actions/*`, `gradle/actions/*`, `anthropics/claude-code-action@*`, `reactivecircus/android-emulator-runner@*`.
  - Workflow permissions: _Read repository contents_. Leave "Allow GitHub Actions to create and approve pull requests" **unchecked**.
- [ ] Actions minutes (private repo): a Gradle build takes about 8–12 minutes, E2E on the emulator about 20–30 minutes per merge into `dev`. Check Settings → Billing.

### 2. Claude GitHub App and token

- [ ] Install the Claude GitHub App on this repository: run `/install-github-app` in Claude Code, or go to <https://github.com/apps/claude>.
- [ ] Run `claude setup-token` on your machine (logged in with the Pro account) and copy the token.
- [ ] Settings → Secrets and variables → Actions → **Secrets** → `CLAUDE_CODE_OAUTH_TOKEN` = that token. **Do not** create `ANTHROPIC_API_KEY`.
- [ ] If every agent run fails with an auth error, the token expired: repeat this step.

### 3. Repository variable

- [ ] Settings → Secrets and variables → Actions → **Variables** → `FACTORY_ENABLED` = `false` for now.
- `FACTORY_HUMAN_OVERRIDE` is **not** a GitHub variable: it only exists on your machine (see section 7) and is ignored in Actions.

### 4. Labels

```bash
gh auth login               # once
scripts/setup-labels.sh     # idempotent; re-run any time
```

This creates the status, type, priority, `area:ui` / `area:core` / `area:infra`, `agent:dev-1` / `dev-2` / `dev-3`, `needs-human` and `test:real-device` labels.

### 5. Rulesets (Settings → Rules → Rulesets → New branch ruleset)

The required checks can only be picked **after they have run once** in the repo. `ci-gate` appears after the first CI run; `tech-lead-review` after the first factory PR is reviewed. You can also type the name.

**`dev` ruleset** (target: `dev`, enforcement: Active):

- [ ] Restrict deletions, Block force pushes.
- [ ] Require a pull request before merging, required approvals **0** (the Tech Lead approves through a status check).
- [ ] Require status checks: `ci-gate` (GitHub Actions) and `tech-lead-review` (any source). **Do not** enable "Require branches to be up to date".
- [ ] Bypass list: **Repository admin – Always**, so you can push `docs/` changes directly to `dev`.

**`main` ruleset** (target: `main`): Restrict deletions, Block force pushes, Require a pull request, Require status check `ci-gate`. Bypass: Repository admin.

The JSON for both is in `.github/rulesets/`.

### 6. Design

The plan artifact on claude.ai needs a login, so agents in CI can't open it. Everything they need is in `docs/design/`: `README.md` (tokens, screen map), `screens/*.html` (the three mockups) and `logo/` (icon, wordmark, Android vector drawables). **When you change the design, update `docs/design/` and push to `dev`.**

### 7. Golden tests (`tests/golden/`) and local edits to `docs/`

A first set of canonical cases is in `tests/golden/`; `tests/golden/README.md` describes the format. **Agents can't change them.** Add cases from your M0 measurements (the 30 IT sentences, real model outputs that broke code).

To let your **local** Claude Code edit `docs/` or `tests/golden/`, create `.claude/settings.local.json` (git-ignored):

```json
{ "env": { "FACTORY_HUMAN_OVERRIDE": "1" } }
```

and start a new Claude Code session. **Delete the file when you're done**, so the hooks protect those folders again. The override is always ignored inside GitHub Actions.

### 8. M0 measurements (human, before the factory starts on M1)

- [ ] Create Deepgram and OpenRouter accounts; top up OpenRouter 10 $ (about 10,8 $ with fees). Keys stay in your password manager and the app, never in the repo or an issue.
- [ ] Measure Deepgram through the phone microphone (English meeting video from a laptop, phone 50 cm away): accuracy, interim and final latency, seconds used per hour.
- [ ] Run the 30 IT sentences through 3–5 free models; pick the default and the fallback order. Try ML Kit EN↔VI on the same sentences.
- [ ] Write the results into `docs/tech-stack.md` (default model, fallback list, measured latency) and add golden cases.

## Start, stop, observe

| Action                  | How                                                                                                                                             |
| ----------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------- |
| **Start**               | Push the factory files to `dev`, run the labels script, set `FACTORY_ENABLED=true`, then Actions → **BA** → _Run workflow_ (or push to `docs/`). |
| **Stop (emergency)**    | Set `FACTORY_ENABLED=false`. Optionally cancel running runs: `gh run list --status in_progress` then `gh run cancel <id>`.                      |
| **Pause one ticket**    | Add `needs-human`. Remove it to resume; the resume sweep picks it up within 30 minutes.                                                        |
| **Fewer parallel Devs** | Lower `MAX_PARALLEL_DEVS` in `.github/factory.env` (roles are enabled in `DEV_ROLES_PRIORITY` order: dev-1, dev-2, dev-3).                     |
| **Change requirements** | Edit `docs/*.md` and push to `dev`. BA creates new tickets or comments on affected open ones.                                                   |
| **Try the app**         | Nothing builds an APK by itself. When you want one, run `scripts/download-latest-apk.ps1` (it starts `debug-apk.yml` and downloads the APK) or Actions → Debug APK → Run workflow, then install it.           |
| **Release**             | Manually: PR `dev` → `main`, merge, tag `v0.x.0`, build `assembleRelease` signed with your own keystore (never committed), attach the APK to a GitHub Release. |
| **Progress**            | Issues filtered by `status:*` labels, or the daily report.                                                                                       |

## Daily: the `needs-human` queue

Filter issues by `label:needs-human`. Each one has an escalation comment that says why:

- **Spec ambiguous / blocked:** answer in the issue (edit the acceptance criteria if needed) and remove `needs-human`.
- **Limit exceeded** (review rounds, CI-fix, rebase, failures): look at the PR, then fix it yourself, close it, or reset the counter (delete the hidden `<!-- factory:counter … -->` comments) and remove `needs-human`.
- **`test:real-device`:** install a debug APK (build it on demand), check the listed items (microphone, background, text-selection menu, real translation quality), then close the issue or open a bug.
- **Workflow change needed:** agents cannot edit `.github/workflows/`. Apply the change described in the PR yourself.

## Claude Pro usage limit

Agents share your Pro quota with claude.ai and local Claude Code. When it runs out, the run finishes **green with a "paused" warning**: labels and counters stay, nothing is escalated. After the reset, the resume sweep re-dispatches unfinished work. To spend less, lower `MAX_PARALLEL_DEVS` or `MAX_DEV_RUNS_PER_DAY`, or switch `MODEL_*` in `factory.env`.

## Daily report

Every day at 08:00 (Vietnam time) a **Claude scheduled task on your computer** (task `devcaption-daily-report` in the Claude desktop app, Scheduled) reads the repo with `gh` and sends you a report of the last 24 hours: done, blocked (`needs-human`), in progress with their Dev, PRs, failed runs. It creates no issue and changes nothing on GitHub. It runs while the app is open and the computer is awake; if the computer was off at 08:00, it runs at the next launch. Each run uses a little of your Claude Pro quota.

## Workflows

| Workflow                       | Trigger                                                                         | What it does                                                                                              |
| ------------------------------ | ------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------- |
| `ci.yml`                       | PR into dev, push to dev, dispatch, called by Tester                            | Spotless, Android lint, unit tests, golden tests, debug build (once `app/` exists), actionlint, shellcheck, Prettier. `ci-gate` is the required check. |
| `ba.yml`                       | push to `docs/**` on dev, dispatch                                              | BA (Opus) creates missing feature tickets → triage                                                        |
| `tech-lead-triage.yml`         | `status:triage` added by a human, dispatch                                      | Splits features into ui / core / infra sub-tickets → `status:ready`                                       |
| `tech-lead-assign.yml`         | every 30 min, dispatch                                                          | Resume sweep (starts each idle Dev's next queued ticket), then queue every eligible ticket on a Dev                                                                       |
| `dev.yml` (+ `_dev-agent.yml`) | dispatch, or a human adding `agent:*` / `status:changes-requested` / `status:needs-rebase` | Plan (Opus) → implement (Sonnet) → PR; one concurrency group per Dev (dev-1, dev-2, dev-3)     |
| `tech-lead-review.yml`         | CI completed on `feat/**` / `fix/**`, dispatch                                  | CI red → back to Dev. Green → review → status + merge.                                                    |
| `conflict-check.yml`           | push to dev, dispatch                                                           | Conflicting PRs → `status:needs-rebase` → Dev                                                             |
| `tester.yml`                   | dispatched after each merge                                                     | Tests → verify ACs → close or file bugs                                                                   |
| `e2e.yml`                      | dispatched after merges, or by the Tester                                       | E2E APK (`-Pe2e=true`) + Maestro on an Android emulator (API 34)                                          |
| `ui-audit.yml`                 | dispatch                                                                        | Compares screens with `docs/design/screens/`, files UI bugs                                               |
| `debug-apk.yml`                | dispatch only (no schedule)                                                     | Debug APK of `dev` as the `devcaption-apk` artifact (7 days)                                              |

## Claude Code hooks (`.claude/settings.json`)

They apply to every Claude Code session in this repo: the agents in CI and your local sessions.

| Hook                 | Event                                                         | Effect                                                                                                                                                                                                                                                        |
| -------------------- | ------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `guard-paths.mjs`    | PreToolUse on Read / Edit / Write / MultiEdit / NotebookEdit  | Blocks reading or writing `.env*` (except examples), `secrets/`, keys, keystores, `keystore.properties`. Blocks writing `docs/**` and `tests/golden/**` (local override `FACTORY_HUMAN_OVERRIDE=1`, ignored in CI). In CI it also blocks writing `.github/**` and `.claude/**`. |
| `guard-bash.mjs`     | PreToolUse on Bash                                            | Blocks pushes to `dev`/`main`, force pushes outside `feat/*` / `fix/*`, remote branch deletion, `gh pr merge` in CI, PRs into `main`, shell reads of `.env` and secret variables, and shell writes into `docs/` or `tests/golden/` (including absolute paths and `cd` into them). Blocks AI attribution in commits and PRs. |
| `format-on-edit.mjs` | PostToolUse on Edit / Write / MultiEdit                       | Runs Prettier on factory files (js/mjs/json/md/yml/html), `ktfmt --google-style` on Kotlin when it is on the PATH, and `shellcheck` on shell scripts. Nothing happens when a tool is missing; CI's `spotlessCheck` is the real gate for Kotlin.                |

`permissions.deny` in the same file blocks `.env`, keystore and secret reads as a second layer.

## Troubleshooting

- **Nothing happens after a label change:** labels added by workflows don't start workflows (by design). Check that the previous run dispatched the next one; otherwise the resume sweep will.
- **Agent run fails at "Run Claude" with an OIDC or app error:** the Claude GitHub App is missing, or the workflow file on the PR branch differs from `dev`. Agent workflows only work from files merged into `dev`.
- **CI's Android job is skipped:** it only runs once `app/build.gradle.kts` exists (created by the foundation ticket).
- **Golden step fails with "no goldenTest task":** `tests/golden/` has fixtures but the foundation ticket has not added the `goldenTest` task yet. That ticket must add it.
