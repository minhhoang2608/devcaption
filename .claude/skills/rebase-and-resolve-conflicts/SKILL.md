---
name: rebase-and-resolve-conflicts
description: How a Dev agent rebases its own feat/* or fix/* PR branch onto the latest dev, resolves conflicts safely, re-runs tests and pushes with --force-with-lease. Load for run reason "rebase" or when a push is rejected as non-fast-forward.
---

# Rebase onto latest dev

You may rewrite history **only on your own `feat/<n>-…` / `fix/<n>-…` branch**, and only with `--force-with-lease`. Never use `--force` or `-f`, never use `+refspec`, and never push to `dev`/`main`. Hooks block those anyway.

## Steps

```bash
git fetch origin
git checkout <branch>                       # the PR head branch, e.g. feat/12-protected-segments
git reset --hard origin/<branch>            # start from what is on GitHub
git rebase origin/dev
```

On conflicts, repeat until the rebase finishes:

1. `git status`, then go through the conflicted files one by one.
2. Understand **both** sides. `dev` contains merged and verified work from other tickets. Keep its behaviour and re-apply your ticket's change on top of it. Never resolve a conflict by just taking "ours" or "theirs" for whole files.
3. Version catalog (`gradle/libs.versions.toml`): keep both sides' entries; if both bumped the same library, keep dev's version unless your ticket needs the newer one. **During a rebase the meaning is inverted**: `--ours` is `dev` (the base you are replaying onto) and `--theirs` is your commit.
4. Room: if both sides raised the database version, put yours on top of dev's (next version number, a new `Migration(n, n+1)`, a new exported schema JSON in `app/schemas/`). Never edit a migration or schema JSON that is already on dev.
5. `res/values/strings.xml`: keep every string from both sides; resolve duplicate names by keeping dev's text.
6. `git add <files>` and `git rebase --continue`.

If a conflict needs a product decision, or a dev change makes your ticket obsolete, run `git rebase --abort` and report `blocked` with the reason and a `topic` (`product` or `code`).

## After the rebase

```bash
./gradlew spotlessCheck lintDebug testDebugUnitTest goldenTest   # see .claude/agents/dev.md
git push --force-with-lease origin <branch>
```

If `--force-with-lease` is rejected, someone else (a human) pushed to the branch. Fetch, inspect the new commits, and rebase again on top of them. Don't overwrite them.

Result: `{"outcome":"pushed","pr":N,"summary":"Rebased on dev <sha7>; resolved conflicts in …"}`, or `no_changes` if the branch was already up to date and mergeable.
