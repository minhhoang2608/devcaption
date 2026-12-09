---
name: translation-logic
description: How DevCaption translates IT text – protected segments (mask code, URLs, commands, identifiers and restore them byte for byte), glossary rules, the IT prompt, the engine chain (OpenRouter → ML Kit fallback), rate limit 18/min and the UTC daily usage counter. Load for any ticket touching translation, glossary, prompt, limits or fallback.
---

# Translation logic

The golden cases in `tests/golden/` (see its README) are the spec. When this skill and a golden case disagree, the golden case wins and you report it.

## Pipeline (text and live mode share it)

```
input → ProtectedSegments.mask → Glossary.apply(pre) → PromptBuilder → FallbackEngine
      → ProtectedSegments.restore → Glossary.apply(post, offline only) → result + engine label
```

## Protected segments

Masked before **any** engine, LLM or ML Kit, and restored exactly afterwards. **The exact rules (order, word boundaries, trailing punctuation, known extensions, error-code patterns) are in `tests/golden/README.md` → `protected-segments`.** In short, earlier wins on overlap:

1. Fenced code blocks (` ``` ` or `~~~`), kept whole including the fences.
2. Inline code in backticks.
3. URLs (`http(s)://…`, `www.…`) and e-mail addresses, without trailing punctuation.
4. Whole lines: shell commands (`$ …`, `git …`, `./gradlew …`), stack-trace lines, log lines.
5. Paths, git branch names (`feat/…`), file names with a known extension.
6. Error codes (`HTTP 503`, `TS2322`, `ECONNREFUSED`) and versions (`v1.2.3`).
7. Identifiers: `camelCase`, `PascalCase` with an inner capital, `snake_case`, `SCREAMING_SNAKE_CASE`, `name()`, `a.b.c` chains, `#123`, `@mention`.

- Each segment becomes a placeholder `⟦0⟧`, `⟦1⟧`, … numbered in order of appearance (U+27E6/U+27E7, unlikely in real text). Whole-line segments keep their leading whitespace outside the placeholder.
- `restore` replaces every placeholder with the original bytes. If the engine output has an unknown, duplicated or missing placeholder (`placeholder_unknown`, `placeholder_duplicated`, `placeholder_missing`), the result is invalid: retry once with the next model, then fall back to ML Kit on the masked text. Never return text with code missing.
- Plain words are not technical: `Deploy`, `API`, `JSON`, `on-call`, `and/or`, `P1` are left to the glossary and the "keep English terms" setting.

## Glossary

- Table `glossary(term, translation, keepEnglish, note)`. Matching is case-insensitive, whole word, longest term first.
- `keepEnglish = true`: the term must appear in English in the result. `translation` set: the result must use it.
- LLM path: the rules go into the prompt as `{glossary_lines}` (`term → translation` or `term → giữ nguyên`). Only terms found in the input are listed (keeps the prompt short).
- Offline (ML Kit) path: terms are masked as `⟦G0⟧`, `⟦G1⟧`… before translation and replaced with the English term as written or the translation afterwards, because ML Kit ignores instructions (golden `glossary/offline_*`).
- Setting "Giữ tiếng Anh thuật ngữ IT phổ biến" (`keep_terms`) switches rule 2 of the prompt.

## Prompt (`PromptBuilder`)

The exact system prompt, line by line, is specified in `tests/golden/README.md` → `prompt` (it matches `docs/tech-stack.md` → "Prompt dịch IT"); live mode adds the last 3 `en → vi` pairs as context and the short-answer line. System message = the rules; user message = the masked text only. `temperature` 0.2. The prompt has a golden test; any wording change is a docs change by a human first.

## Engines

- `TranslateEngine { suspend fun translate(req): TranslateResult }`; `TranslateResult(text, engine = LLM(model) | OFFLINE, …)`.
- `FallbackEngine(primary = OpenRouter, fallback = ML Kit)`:
  - Before calling OpenRouter, check `RateLimiter` (18 calls per rolling 60 s) and `UsageCounter` (daily cap from settings, default 1 000). Over either → offline right away.
  - No OpenRouter key → offline with a "missing key" hint.
  - OpenRouter: try the chosen model, then the next model in the user's list on 429/5xx/timeout/invalid placeholders (at most 2 models per request). 402 (no credit) → offline at once; 401 → offline at once and tell the user the key is invalid.
  - Timeout **6 s** per request (OkHttp `callTimeout`), then offline.
  - "Chỉ dùng offline" setting → always ML Kit, no network call at all.
  - Every result says which engine produced it; the UI shows "offline" for ML Kit.
- ML Kit: EN↔VI model (~30 MB). Download on Wi-Fi from Cài đặt; until it is downloaded the offline path returns `offline_model_missing` instead of hanging.
- The decision table is golden `fallback/`.

## Usage counting

- `usage_day(date, openRouterCalls, deepgramSeconds, sonioxSeconds)` keyed by the **UTC** date (`LocalDate.now(ZoneOffset.UTC)`), because OpenRouter resets its free quota at 00:00 UTC (07:00 in Vietnam). Count only calls that reached OpenRouter (including 429).
- The 18/min limiter is in memory (resets on process death is fine).
