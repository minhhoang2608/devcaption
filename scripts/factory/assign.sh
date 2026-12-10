#!/usr/bin/env bash
# Tech Lead assignment helpers (tech-lead-assign.yml).
#   assign.sh collect - find tickets that are eligible (status:ready, no Dev yet, dependencies merged) and the
#                       current work and queue of every Dev, write .factory/input.json
#                       outputs: needed (true when at least one ticket can be assigned)
#   assign.sh apply   - validate and apply Claude's assignments (queue the ticket on the Dev), then start the
#                       next ticket of every Dev that has nothing running
#
# Assignment does not wait for a Dev to be free: a Dev can hold many tickets. A queued ticket stays
# status:ready and gets the agent:<role> label; the Dev starts it when it finishes its current ticket
# (dev_next in lib.sh).
# shellcheck source=scripts/factory/lib.sh
source "$(dirname "$0")/lib.sh"

cmd="${1:?command required}"
INPUT=.factory/input.json

# shellcheck disable=SC2016
collect() {
  mkdir -p .factory
  local role tickets roles='[]'
  for role in $(enabled_roles); do
    tickets="$(gh issue list --state open --label "agent:$role" --limit 100 --json number,title,body,labels \
      --jq '[.[] | select([.labels[].name] | (index("needs-human") or index("type:epic")) | not)
                 | {number, title, body: (.body[0:600]),
                    status: ([.labels[].name | select(startswith("status:"))] | first // ""),
                    labels: [.labels[].name]}]')"
    roles="$(jq -c --arg role "$role" --argjson t "$tickets" '. + [{
      role: $role,
      working: [$t[] | select(.status == "status:in-progress" or .status == "status:changes-requested" or .status == "status:needs-rebase")],
      in_review: [$t[] | select(.status == "status:review") | {number, title}],
      queued: [$t[] | select(.status == "status:ready")]}]' <<<"$roles")"
    log "$role: $(jq -r --arg r "$role" '.[] | select(.role == $r) | "\(.working | length) working, \(.queued | length) queued"' <<<"$roles")"
  done

  # Eligible: ready, not yet given to a Dev, not an epic, dependencies merged.
  local eligible='[]' row n body dep ok
  while IFS= read -r row; do
    [[ -z "$row" ]] && continue
    n="$(jq -r .number <<<"$row")"
    body="$(jq -r '.body // ""' <<<"$row")"
    ok=true
    for dep in $( { deps_of_body "$body"; waiting_blockers "$n"; } | sort -u); do
      if ! dep_satisfied "$dep"; then ok=false; log "#$n waits for #$dep"; fi
    done
    if [[ "$ok" == true ]]; then eligible="$(jq -c --argjson r "$row" '. + [$r]' <<<"$eligible")"; fi
  done < <(gh issue list --state open --label status:ready --limit 100 --json number,title,body,labels \
    --jq '.[] | select([.labels[].name] | (index("needs-human") or index("type:epic") or any(startswith("agent:"))) | not)
              | {number, title, body: (.body[0:1500]), labels: [.labels[].name]} | @json')

  jq -n --argjson roles "$roles" --argjson eligible "$eligible" '{roles: $roles, eligible: $eligible}' >"$INPUT"

  local n_eligible
  n_eligible="$(jq '.eligible | length' "$INPUT")"
  summary "Eligible tickets: $n_eligible · queues: $(jq -r '[.roles[] | "\(.role)=\(.working | length)+\(.queued | length)"] | join(" ")' "$INPUT") (working+queued)"
  if ((n_eligible > 0)); then set_output needed true; else set_output needed false; fi
}

apply() {
  : "${OUTCOME:?}"
  case "$OUTCOME" in
    paused) return 0 ;;
    failed) echo "::error::Assignment run failed"; exit 1 ;;
  esac
  local roles eligible used_issues="" touched="" row issue role reason ahead
  local -A added=()
  roles="$(enabled_roles)"
  eligible="$(jq -r '[.eligible[].number] | join(" ")' "$INPUT")"
  while IFS= read -r row; do
    issue="$(jq -r .issue <<<"$row")"
    role="$(jq -r .role <<<"$row")"
    reason="$(jq -r '.reason // ""' <<<"$row")"
    if ! is_in_list "$role" "$roles"; then
      log "rejecting #$issue -> $role (not an enabled Dev role)"; continue
    fi
    if ! is_in_list "$issue" "$eligible" || is_in_list "$issue" "$used_issues"; then
      log "rejecting #$issue -> $role (ticket not eligible or already used)"; continue
    fi
    used_issues="$used_issues $issue"
    is_in_list "$role" "$touched" || touched="$touched $role"
    ahead="$(jq -r --arg r "$role" '.roles[] | select(.role == $r) | (.working | length) + (.in_review | length) + (.queued | length)' "$INPUT")"
    ahead=$((ahead + ${added[$role]:-0}))
    added[$role]=$((${added[$role]:-0} + 1))
    gh issue edit "$issue" --add-label "agent:$role" >/dev/null
    set_status "$issue" status:ready
    comment "$issue" ":busts_in_silhouette: **Assigned to $role** (queued, $ahead ticket(s) ahead). $reason

$role starts it as soon as it finishes the tickets before it."
    summary "Assigned #$issue -> $role"
  done < <(jq -c '.assignments[]?' "$RESULT_FILE")

  # Every Dev with nothing running starts its next queued ticket now. A busy Dev (ticket not merged yet) takes it after its PR is merged.
  for role in $touched; do dev_next "$role"; done
}

case "$cmd" in
  collect) collect ;;
  apply) apply ;;
  *) echo "unknown command $cmd" >&2; exit 2 ;;
esac
