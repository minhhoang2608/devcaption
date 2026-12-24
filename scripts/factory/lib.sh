#!/usr/bin/env bash
# Shared helpers for factory workflow scripts.
# Requires: gh, jq, and env GH_TOKEN + GH_REPO (owner/repo). Source it, do not execute it.
# shellcheck shell=bash

set -euo pipefail

: "${GH_REPO:?GH_REPO must be set (owner/repo)}"

# Used by the scripts that source this file.
# shellcheck disable=SC2034
ACTIVE_DEV_STATUSES="status:in-progress status:review status:changes-requested status:needs-rebase"
# shellcheck disable=SC2034
DEV_ROLES="dev-1 dev-2 dev-3"
RESULT_FILE="${RESULT_FILE:-.factory/result.json}"
RUN_URL="${GITHUB_SERVER_URL:-https://github.com}/${GH_REPO}/actions/runs/${GITHUB_RUN_ID:-0}"

log() { echo "[factory] $*" >&2; }
notice() { echo "::notice::$*"; }

# Write key=value to $GITHUB_OUTPUT (or stdout when run locally).
set_output() {
  if [[ -n "${GITHUB_OUTPUT:-}" ]]; then
    echo "$1=$2" >>"$GITHUB_OUTPUT"
  else
    echo "$1=$2"
  fi
}

summary() {
  if [[ -n "${GITHUB_STEP_SUMMARY:-}" ]]; then
    echo "$*" >>"$GITHUB_STEP_SUMMARY"
  fi
  log "$*"
}

is_in_list() { # is_in_list <word> <space separated list>
  local w
  for w in $2; do [[ "$w" == "$1" ]] && return 0; done
  return 1
}

# ---------- labels ----------

issue_labels() { gh issue view "$1" --json labels --jq '.labels[].name'; }

has_label() { issue_labels "$1" | grep -qxF -- "$2"; }

issue_state() { gh issue view "$1" --json state --jq '.state'; }

current_status() { issue_labels "$1" | grep -E '^status:' | head -n1 || true; }

# Replace every status:* label with exactly one new status.
set_status() {
  local issue="$1" new="$2" l
  local -a args=(--add-label "$new")
  while IFS= read -r l; do
    [[ -z "$l" ]] && continue
    if [[ "$l" == status:* && "$l" != "$new" ]]; then args+=(--remove-label "$l"); fi
  done < <(issue_labels "$issue")
  gh issue edit "$issue" "${args[@]}" >/dev/null
  log "#$issue -> $new"
}

clear_status() {
  local issue="$1" l
  local -a args=()
  while IFS= read -r l; do
    [[ "$l" == status:* ]] && args+=(--remove-label "$l")
  done < <(issue_labels "$issue")
  if ((${#args[@]} > 0)); then gh issue edit "$issue" "${args[@]}" >/dev/null; fi
}

role_of_issue() { issue_labels "$1" | sed -n 's/^agent://p' | head -n1; }

# ---------- comments / counters ----------

comment() { gh issue comment "$1" --body "$2" >/dev/null; }

counter_marker() { printf '<!-- factory:counter %s -->' "$1"; }

# Number of times counter <name> was incremented on issue/PR <n> since the last decision
# (<!-- factory:decision ... -->): a Tech Lead or BA decision starts every limit afresh.
counter_get() {
  local marker
  marker="$(counter_marker "$2")"
  gh api --paginate "repos/$GH_REPO/issues/$1/comments?per_page=100" \
    --jq ".[] | .body | if contains(\"<!-- factory:decision \") then \"D\" elif contains(\"$marker\") then \"C\" else empty end" |
    awk '$0=="D"{n=0} $0=="C"{n++} END{print n+0}'
}

# Increment counter <name> on issue <n> with a visible message; prints the new value.
counter_inc() {
  comment "$1" "$(counter_marker "$2")
$3"
  counter_get "$1" "$2"
}

# The factory never asks a human (only phone-only checks go to the Real-device checklist).
# When a ticket is stuck – a limit is exceeded, an agent is blocked, a product question comes up – an agent
# decides instead: the Tech Lead for code and process, the BA for flow, docs, design, UI/UX and copy.
# The decision is posted on the ticket (<!-- factory:decision <decider> -->) and the owner reads it in the
# daily report. Usage: escalate <issue> <reason> [tech-lead|ba]
escalate() {
  local issue="$1" reason="$2" decider="${3:-tech-lead}" who
  [[ "$decider" == ba ]] && who="BA" || who="Tech Lead"
  comment "$issue" "<!-- factory:decision-request $decider -->
:thinking: **Decision needed ($who).** $reason

No human is needed: the $who decides and the factory continues. ([run]($RUN_URL))"
  notice "#$issue sent to the $who for a decision: $reason"
  dispatch decide.yml -f issue="$issue" -f decider="$decider" || log "could not dispatch decide.yml for #$issue"
}

# Prints the decider (tech-lead|ba) when the ticket's latest decision request has no decision after it.
pending_decider() {
  gh api --paginate "repos/$GH_REPO/issues/$1/comments?per_page=100" \
    --jq '.[] | .body | (capture("<!-- factory:decision-request (?<d>[a-z-]+) -->") | "R " + .d),
                       (select(contains("<!-- factory:decision ")) | "D")' |
    awk '$1=="R"{p=$2} $1=="D"{p=""} END{if (p!="") print p}'
}

# Called when an agent run failed (not paused). Counts failures and asks the Tech Lead past the limit.
record_failure() {
  local issue="$1" what="$2" n
  n="$(counter_inc "$issue" failure ":warning: $what failed without a valid result ([run]($RUN_URL)).")"
  if ((n > ${MAX_AGENT_FAILURES:-2})); then
    escalate "$issue" "$what failed $n times (limit MAX_AGENT_FAILURES=${MAX_AGENT_FAILURES:-2})."
  else
    # Retry through the resume sweep once the ticket counts as stale. GitHub's cron is best effort and
    # can skip the sweep for hours, so do not wait for it.
    "$(dirname "${BASH_SOURCE[0]}")/resume-timer.sh" after $((${RESUME_STALE_MINUTES:-20} + 2)) ||
      log "could not set the resume timer; the next resume sweep will retry #$issue"
  fi
}

# ---------- branches / PRs ----------

# feat/12-slug or fix/12-slug -> 12
issue_from_branch() {
  if [[ "$1" =~ ^(feat|fix)/([0-9]+)(-|$) ]]; then echo "${BASH_REMATCH[2]}"; fi
}

# Open PR into dev for an issue, by branch naming convention.
pr_for_issue() {
  gh pr list --state open --base dev --json number,headRefName --limit 100 \
    --jq ".[] | select(.headRefName | test(\"^(feat|fix)/$1(-|$)\")) | .number" | head -n1
}

set_commit_status() { # sha state description
  gh api -X POST "repos/$GH_REPO/statuses/$1" \
    -f state="$2" -f context=tech-lead-review -f description="$3" -f target_url="$RUN_URL" >/dev/null
}

tech_lead_status() { # sha -> success|failure|pending|""
  gh api "repos/$GH_REPO/commits/$1/status" \
    --jq '[.statuses[] | select(.context=="tech-lead-review")][0].state // ""'
}

# ---------- workflows ----------

# Explicit hand-off: events created with GITHUB_TOKEN do not start workflows,
# but workflow_dispatch does. Usage: dispatch <workflow.yml> [-f key=value ...]
dispatch() {
  local wf="$1"
  shift
  # Claude Duet works outside GitHub Actions: it looks for its own tickets, so there is no Dev run to start.
  if [[ "$wf" == dev.yml && " $* " == *" role=claude-duet "* ]]; then
    log "ticket belongs to Claude Duet; no Dev run: $*"
    return 0
  fi
  gh workflow run "$wf" --ref "${FACTORY_REF:-dev}" "$@"
  log "dispatched $wf $*"
}

# Display titles of runs of <workflow.yml> that are queued or running.
active_runs() {
  gh run list --workflow "$1" --limit 50 --json status,displayTitle \
    --jq '.[] | select(.status != "completed") | .displayTitle'
}

# ---------- tickets ----------

# Issue numbers referenced as dependencies in a body: "Depends on #12", "Blocked by #3, #4".
deps_of_body() {
  grep -iE '(depends on|blocked by)' <<<"$1" | grep -oE '#[0-9]+' | tr -d '#' | sort -u || true
}

# A dependency is satisfied once it is merged into dev (status:testing / status:done) or closed.
dep_satisfied() {
  local info
  info="$(gh issue view "$1" --json state,labels --jq '[.state] + [.labels[].name] | join(" ")' 2>/dev/null || echo MISSING)"
  [[ "$info" == CLOSED* || "$info" == *status:testing* || "$info" == *status:done* ]]
}

# Dependencies a Dev reported as missing: the last "<!-- factory:waiting 316 321 -->" marker on the ticket.
waiting_blockers() {
  gh api --paginate "repos/$GH_REPO/issues/$1/comments?per_page=100" \
    --jq '[.[].body | capture("<!-- factory:waiting (?<b>[0-9 ]+) -->")? | .b] | last // empty' |
    tr ' ' '\n' | grep -E '^[0-9]+$' | sort -u || true
}

# Park a ticket whose dependencies are not on dev yet: back to status:ready, Dev freed, no needs-human.
# Assign picks it up again once every blocker is satisfied (assign.sh reads the marker).
park_waiting() {
  local issue="$1" blockers="$2" reason="$3" role
  role="$(role_of_issue "$issue")"
  set_status "$issue" status:ready
  if [[ -n "$role" ]]; then gh issue edit "$issue" --remove-label "agent:$role" >/dev/null; fi
  comment "$issue" "<!-- factory:waiting $blockers -->
:hourglass_flowing_sand: **Waiting for dependencies** (#${blockers// /, #}). $reason

No human is needed: the ticket returns to \`status:ready\` and is assigned again once those tickets are merged into dev. ([run]($RUN_URL))"
  notice "#$issue is waiting for: $blockers"
  if [[ -n "$role" ]]; then dev_next "$role" || log "could not start the next ticket of $role"; fi
  kick_assign
}

# Sub-tickets recorded on a parent feature by triage (<!-- factory:children 12 13 -->).
children_of() {
  gh api --paginate "repos/$GH_REPO/issues/$1/comments?per_page=100" \
    --jq '.[].body | capture("<!-- factory:children (?<c>[0-9 ]+) -->")? | .c' | tr ' ' '\n' | grep -E '^[0-9]+$' | sort -u || true
}

# Parent features (type:epic) whose sub-tickets are all closed: ready for end-to-end verification.
completed_parents() {
  local p c kids open
  for p in $(gh issue list --state open --label type:epic --limit 100 --json number,labels \
    --jq '.[] | select([.labels[].name] | index("needs-human") | not) | .number'); do
    kids="$(children_of "$p")"
    [[ -z "$kids" ]] && continue
    open=false
    for c in $kids; do
      if [[ "$(issue_state "$c" 2>/dev/null || echo CLOSED)" == OPEN ]]; then open=true; break; fi
    done
    # if, not "[[ ]] && echo": a false last test would make the function (and, under set -e, the caller) fail.
    if [[ "$open" == false ]]; then echo "$p"; fi
  done
}

# True while bug <n> is open. A bug that triage merged into another ticket (closed with
# <!-- factory:duplicate-of M -->) counts as open until ticket M is closed.
bug_is_open() {
  local n="$1" target hop
  for hop in 1 2 3; do
    [[ "$(issue_state "$n" 2>/dev/null || echo CLOSED)" == OPEN ]] && return 0
    target="$(gh api --paginate "repos/$GH_REPO/issues/$n/comments?per_page=100" \
      --jq '.[].body | capture("<!-- factory:duplicate-of (?<n>[0-9]+) -->")? | .n' 2>/dev/null | tail -n1 || true)"
    [[ -z "$target" || "$target" == "$n" ]] && return 1
    log "bug #$n was merged into #$target (hop $hop)"
    n="$target"
  done
  return 1
}

# Tickets to verify: status:testing tickets plus completed parent features,
# minus those blocked by an open bug the Tester filed.
testing_candidates() {
  local n bugs b blocked
  while IFS= read -r n; do
    [[ -z "$n" ]] && continue
    blocked=false
    bugs="$(gh api --paginate "repos/$GH_REPO/issues/$n/comments?per_page=100" \
      --jq '.[].body | capture("<!-- factory:blocking-bug (?<n>[0-9]+) -->")? | .n' || true)"
    for b in $bugs; do
      if bug_is_open "$b"; then blocked=true; fi
    done
    if [[ "$blocked" == false ]]; then echo "$n"; fi
  done < <(
    gh issue list --state open --label status:testing --limit 100 --json number,labels \
      --jq '.[] | select([.labels[].name] | index("needs-human") | not) | .number'
    completed_parents
  )
}

# Merge commit (on dev) of the merged PR of ticket <n>; empty when none is found.
merge_commit_of_issue() {
  gh pr list --state merged --base dev --limit 100 --json mergeCommit,headRefName     --jq ".[] | select(.headRefName | test(\"^(feat|fix)/$1(-|$)\")) | .mergeCommit.oid" | head -n1
}

# Start an E2E run unless one is already queued or running (it re-triggers the Tester when it finishes).
#
# It skips the run when it could not tell anything new:
#  - the last completed run was on the current dev head (the Tester asked again, but nothing changed), or
#  - a batch is still being merged (a Dev ticket is in progress, in review or sent back), unless the last
#    run is older than E2E_MAX_DEFER_MINUTES: with three Devs there is almost always a ticket in flight,
#    and tickets in status:testing must not wait for E2E evidence forever.
# Dispatching e2e.yml by hand always runs.
kick_e2e() {
  local active head last busy age
  active="$(gh run list --workflow e2e.yml --limit 20 --json status --jq '[.[] | select(.status != "completed")] | length')"
  if [[ "$active" != 0 ]]; then
    log "E2E already queued or running"
    return 0
  fi
  head="$(gh api "repos/$GH_REPO/commits/dev" --jq .sha)"
  last="$(gh run list --workflow e2e.yml --status completed --limit 1 --json headSha --jq '.[0].headSha // ""')"
  if [[ -n "$last" && "$last" == "$head" ]]; then
    log "E2E skipped: the last run was already on dev ${head:0:7}"
    return 0
  fi
  busy="$(gh issue list --state open --limit 100 --json number,labels --jq '[.[]
    | select([.labels[].name] | index("needs-human") | not)
    | select([.labels[].name] | any(. == "status:in-progress" or . == "status:review" or . == "status:changes-requested"))] | length')"
  if [[ "$busy" != 0 ]]; then
    age="$(gh run list --workflow e2e.yml --status completed --limit 1 --json updatedAt \
      --jq '.[0].updatedAt // empty | (now - fromdateiso8601) / 60 | floor')"
    if [[ -n "$age" ]] && ((age < ${E2E_MAX_DEFER_MINUTES:-180})); then
      log "E2E deferred: $busy ticket(s) still being worked on (last run ${age} min ago)"
      return 0
    fi
    log "E2E not deferred: $busy ticket(s) in flight, but the last run is ${age:-?} min old"
  fi
  dispatch e2e.yml || log "could not dispatch e2e.yml"
}

# Read a field from the agent result file.
result_get() { jq -r "$1 // empty" "$RESULT_FILE"; }

# PR title, body, conversation and reviews as markdown. Uses REST-backed JSON fields on purpose:
# `gh pr view --comments` also queries the check rollup over GraphQL, which needs `checks: read`
# that the agent jobs do not have.
pr_conversation() {
  gh pr view "$1" --json title,body,author,comments,reviews --jq '
    "# PR #'"$1"': \(.title)\n\n**Author:** \(.author.login)\n\n\(.body)\n",
    (.comments[] | "\n---\n**\(.author.login)** (\(.createdAt)):\n\n\(.body)"),
    (.reviews[] | select(.body != "") | "\n---\n**\(.author.login)** review (\(.state)):\n\n\(.body)")'
}

# Continuous assignment: ask the Tech Lead to assign right away instead of waiting for the 30-minute
# sweep. Call it whenever new tickets become ready or a merge may have unblocked one. The assign
# workflow only calls Claude when there is an eligible ticket, and a pending run is collapsed
# by its concurrency group, so extra kicks are cheap. Never fails the caller.
kick_assign() {
  dispatch tech-lead-assign.yml || log "could not dispatch tech-lead-assign.yml"
}

# ---------- Dev queues ----------
# A ticket that is assigned but not started is QUEUED: status:ready + agent:<role>. A Dev holds at most
# MAX_QUEUED_PER_DEV queued tickets; the others stay unassigned, so the first Dev with room gets them.
# A Dev codes one ticket at a time, but does not sit idle while CI and the Tech Lead work on its PR: it starts
# its next queued ticket (dev_next) as long as at most MAX_PRS_WAITING_PER_DEV of its PRs wait for review.
# A PR that is sent back or needs a rebase comes first. The resume sweep covers lost hand-offs.

# Dev roles enabled by MAX_PARALLEL_DEVS, in DEV_ROLES_PRIORITY order (space separated).
enabled_roles() {
  tr ',' '\n' <<<"${DEV_ROLES_PRIORITY:-dev-1,dev-2,dev-3}" | head -n "${MAX_PARALLEL_DEVS:-3}" | tr '\n' ' '
}

# Issue numbers queued for <role>, best first: priority (p0 first), bugs before features, then oldest.
# shellcheck disable=SC2016
queued_for_role() {
  gh issue list --state open --label "agent:$1" --label status:ready --limit 100 --json number,labels \
    --jq '[.[] | select([.labels[].name] | (index("needs-human") or index("type:epic")) | not)
              | [.labels[].name] as $l
              | {n: .number,
                 p: (($l | map(select(startswith("priority:p")) | .[10:]) | first // "9") | tonumber),
                 b: (if ($l | index("type:bug")) then 0 else 1 end)}]
          | sort_by([.p, .b, .n]) | .[].n'
}

# shellcheck disable=SC2016
# True when a ticket of <role> needs the Dev itself now: in progress, sent back or rebasing.
role_has_active_work() {
  local found
  found="$(gh issue list --state open --label "agent:$1" --limit 100 --json number,labels \
    --jq '.[] | select(([.labels[].name] | index("needs-human") | not)
                       and ([.labels[].name] | any(. == "status:in-progress" or . == "status:changes-requested" or . == "status:needs-rebase")))
              | .number')"
  [[ -n "$found" ]]
}

# Number of tickets of <role> whose PR waits for CI, the Tech Lead or the merge.
# shellcheck disable=SC2016
role_prs_waiting() {
  gh issue list --state open --label "agent:$1" --label status:review --limit 100 --json number,labels \
    --jq '[.[] | select([.labels[].name] | index("needs-human") | not)] | length'
}

# Display titles of queued or running dev.yml runs of <role>, not counting the current run.
other_dev_runs() {
  gh run list --workflow dev.yml --limit 50 --json databaseId,status,displayTitle \
    --jq ".[] | select(.status != \"completed\" and ((.databaseId | tostring) != \"${GITHUB_RUN_ID:-0}\") and (.displayTitle | contains(\"($1 \")))
          | .displayTitle"
}

# Start the next queued ticket of <role> whose dependencies are merged. Does nothing when the Dev already has
# another run queued or running (that run calls dev_next itself when it ends), has a ticket in progress or sent
# back (the resume sweep re-dispatches it if its run was lost), or has too many PRs waiting (the next merge
# calls dev_next).
dev_next() {
  local role="$1" n body dep ok waiting
  if [[ -n "$(other_dev_runs "$role")" ]]; then
    log "$role already has a run queued or running"
    return 0
  fi
  if role_has_active_work "$role"; then
    log "$role has a ticket in progress"
    return 0
  fi
  waiting="$(role_prs_waiting "$role")"
  if ((waiting > ${MAX_PRS_WAITING_PER_DEV:-1})); then
    log "$role has $waiting PRs waiting for review or merge"
    return 0
  fi
  for n in $(queued_for_role "$role"); do
    body="$(gh issue view "$n" --json body --jq .body)"
    ok=true
    for dep in $( { deps_of_body "$body"; waiting_blockers "$n"; } | sort -u); do
      if ! dep_satisfied "$dep"; then ok=false; log "#$n waits for #$dep"; break; fi
    done
    if [[ "$ok" == true ]]; then
      dispatch dev.yml -f issue="$n" -f role="$role" -f reason=assigned
      summary "$role takes its next queued ticket: #$n"
      return 0
    fi
  done
  log "$role has no queued ticket ready to start"
}
