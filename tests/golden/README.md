# Golden tests

Canonical cases for DevCaption's translation logic. **Human-owned: agents never create, edit or delete files here** (hooks block it). If a case looks wrong, report `blocked`; never change a case to make code pass.

The runner is `./gradlew goldenTest`: a JUnit 5 `@TestFactory` tagged `golden` that reads every `*.json` under this folder (path in the system property `golden.dir`), dispatches on the domain folder (and `input.op` where present) and compares the result with `expected` exactly (strings byte for byte, lists in order). `testDebugUnitTest` excludes the tag.

Every file has the shape:

```json
{ "name": "…", "input": { … }, "expected": { … } }
```

An expected `{ "error": "<code>" }` means the function must fail with exactly that error code (a sealed result or exception carrying the code).

## `protected-segments/`

### `op: "mask"` → `{ "masked": String, "segments": [String] }`

Finds technical segments, replaces each with a placeholder `⟦n⟧` (U+27E6, decimal index, U+27E7) and returns the originals. Indices follow the **order of appearance** (start offset). When two rules overlap, the one **higher in this list wins** and the other is dropped; a segment is never nested inside another.

1. **Fenced code blocks**: from a line that starts with ` ``` ` or `~~~` (optional language) to the next line that starts with the same fence, inclusive. The segment is the whole block without the final newline.
2. **Inline code**: `` `…` `` on one line, including the backticks.
3. **URLs**: `http://` or `https://` or `www.` followed by non-space characters; **e-mail** addresses. Trailing `.,;:!?` and an unbalanced trailing `)` are not part of the URL.
4. **Whole-line segments** (the line content after leading whitespace, up to the end of the line; the leading whitespace stays outside the placeholder):
   - command lines: starting with `$ `, or with one of `git`, `npm`, `npx`, `yarn`, `pnpm`, `./gradlew`, `gradle`, `docker`, `kubectl`, `curl`, `adb`, `pip`, `python`, `node`, `cd`, `ls`, `sudo`, `brew` followed by a space (lower case, as written);
   - stack-trace lines: `at <qualified.name>(<File>:<line>)`, or a qualified name ending in `Exception` or `Error` followed by `:`, or starting with `Caused by:`;
   - log lines: starting with a date-time `YYYY-MM-DD[ T]HH:MM`, or whose first word is one of `ERROR`, `WARN`, `INFO`, `DEBUG`, `FATAL`.
5. **Paths and file names**:
   - a path that starts with `/`, `./`, `../`, `~/` or a drive (`C:\`), up to the next whitespace;
   - `a/b/c` with 3 or more segments, or with a last segment that has a known extension;
   - git branch names starting with `feat/`, `fix/`, `chore/`, `bugfix/`, `hotfix/`, `release/`;
   - a bare file name `name.ext` (dots allowed in the name) with a known extension.
   - Known extensions: `kt kts java xml gradle json yaml yml toml properties md txt log sql sh ts tsx js jsx py html css lock apk`.
   - Trailing `.,;:!?)` are excluded, as for URLs.
6. **Error codes and versions**: `HTTP <3 digits>`; `[A-Z]{1,4}-?\d{3,}` (`TS2322`, `ORA-00942`); the errno names `ENOENT EACCES EPERM ECONNREFUSED ECONNRESET ETIMEDOUT EADDRINUSE`; versions `v?\d+\.\d+\.\d+` with optional suffix (`-rc1`).
7. **Identifiers** (as a whole word):
   - `camelCase` (lower-case start with an upper-case letter inside), `PascalCase` with an upper-case letter after the first one, `snake_case`, `SCREAMING_SNAKE_CASE` (needs an underscore);
   - a call `name()` (empty parentheses, included in the segment);
   - member chains with 3 or more parts `a.b.c` that are not file names;
   - `#<digits>` issue references and `@name` mentions.

Not technical: plain words in any case (`deploy`, `API`, `JSON`, `QA`), hyphenated words (`on-call`), `and/or`, numbers on their own, `P1`. Those are left to the glossary.

### `op: "restore"` → `{ "text": String }` or an error

Replaces every `⟦n⟧` in `translated` with `segments[n]`. Placeholders may appear in any order. Checks, in this order:

- `placeholder_unknown`: a placeholder index ≥ `segments.size`;
- `placeholder_duplicated`: a placeholder appears more than once;
- `placeholder_missing`: a segment's placeholder does not appear (an altered form such as `⟦ 0 ⟧` counts as missing).

## `glossary/`

`glossary` entries: `{ term, translation, keepEnglish }`. Matching is case-insensitive and whole-word (a hyphen is part of a word; `⟦…⟧` placeholders never match). When terms overlap, the **longest** term wins.

| `op`              | Input                                   | Expected                                                                                                                         |
| ----------------- | --------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------- |
| `match`           | `glossary`, `text`                      | `terms`: canonical glossary terms found, in order of first appearance, each once                                                 |
| `prompt_lines`    | `glossary`, `text`                      | `lines`: `- <term> → giữ nguyên` (keepEnglish) or `- <term> → <translation>`, same order as `match`                             |
| `offline_mask`    | `glossary`, `text`                      | `masked` with `⟦G0⟧, ⟦G1⟧…` per occurrence in order; `terms[i]`: `source` = the text as written, `replacement` = `source` if keepEnglish else `translation` |
| `offline_restore` | `terms`, `translated` (ML Kit output)   | `text` with each `⟦Gi⟧` replaced by `terms[i].replacement`; a missing `⟦Gi⟧` is not an error                                    |

## `prompt/`

Input: `mode` (`text` or `live`), `src`, `dst` (`en`/`vi`), `keepTerms`, `glossaryLines` (from `prompt_lines`), `maskedText`, and for `live` a `context` list of `{ en, vi }` (oldest first). Expected: `system`, `user`, `temperature` (0.2). `user` is `maskedText` unchanged. `system` is these lines joined with `\n`, no trailing newline:

```text
Bạn là phiên dịch viên chuyên ngành phần mềm.
Dịch từ <tiếng Anh|tiếng Việt> sang <tiếng Việt|tiếng Anh>.
Quy tắc:
1. Giữ nguyên code block, inline code, tên biến, hàm, class, đường dẫn, URL, lệnh, log, mã lỗi, và mọi chỗ giữ dạng ⟦số⟧ đúng vị trí.
2. <Giữ tiếng Anh|Dịch> các thuật ngữ IT phổ biến (deploy, merge, pull request...).
3. Bắt buộc theo bảng thuật ngữ:            ← followed by one glossary line per line,
                                               or "3. Bắt buộc theo bảng thuật ngữ: (không có)" when there are none
4. Văn phong tự nhiên như kỹ sư Việt Nam trao đổi.
5. Chỉ trả về bản dịch, không giải thích.
```

`live` mode appends `Ngữ cảnh 3 câu trước:`, then one line `- <en> → <vi>` for each of the **last 3** context entries (or `- (chưa có)` when empty), then `Dịch ngắn gọn, giữ ý, không thêm thông tin.`

## `rate-limit/`

Input: `limit`, `windowMs`, `requestsAtMs` (non-decreasing). Expected `allowed[i]`. A request at time `t` is allowed when fewer than `limit` **allowed** requests happened in `(t - windowMs, t]`; denied requests do not count.

## `usage-day/`

- `op: "date"`: `instant` (ISO-8601 with offset) → `date` = the **UTC** calendar date (OpenRouter resets at 00:00 UTC = 07:00 in Vietnam).
- `op: "count"`: `callsAt` → `perDay` map of UTC date to number of calls.
- `op: "remaining"`: `dailyCap`, `usedToday`, `newCalls` → `allowed` per new call and `remainingAfter`.

## `caption-queue/`

Input `events` in time order: `final` (`atMs`, `speaker`, `text`), `interim` (ignored by the queue), `utterance_end`, `stop`; optional `rateLimit` (default 18 per 60 000 ms). Expected `batches` in order: `flushAtMs`, `reason`, `speaker`, `sentences`, `engine`.

- The first `final` in an empty queue opens a batch at its `atMs`.
- A batch is flushed when: `window` — 3 000 ms after it opened; `size` — it reaches 3 sentences (flushed at the third one's `atMs`); `speaker` — a `final` from another speaker arrives (that final then opens a new batch); `utterance_end`; `stop`. A window expiry at the same ms as a new `final` is processed first.
- Each flushed batch is one translation request. It is `llm` when the rate limiter allows it (see `rate-limit`), otherwise `offline`. Offline batches do not count toward the limit.

## `fallback/`

Input: `models` (user order), `outcomes` per model (`ok`, `429`, `500`, `timeout`, `bad_placeholders`, `402`, `401`), `offlineOnly`, `rateLimited`, `dailyCapReached`, `offlineModelReady`, `hasKey`. Expected: `engine` (`llm`, `offline`, `error`), `model` (for `llm`), `calls` (models actually called, in order), optional `warning` or `error`.

1. `offlineOnly`, `rateLimited`, `dailyCapReached` or no key → no call; offline (`warning: openrouter_key_missing` when there is no key).
2. Otherwise call models in order, **at most 2**. `429`, `500`, `timeout` (6 s) and `bad_placeholders` (restore failed) → next model. `402` (no credit) → offline at once. `401` → offline at once with `warning: openrouter_key_invalid`.
3. Every path that ends offline needs the ML Kit model: if `offlineModelReady` is false the result is `engine: error`, `error: offline_model_missing`.

## Adding cases

Add a JSON file in the right folder with a unique, descriptive file name. Good sources: sentences from the M0 test set where a model dropped or changed code, real log lines from your projects, glossary terms that matched wrongly. Re-run `./gradlew goldenTest`.
