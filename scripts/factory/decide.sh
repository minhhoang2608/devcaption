#!/usr/bin/env bash
# Decision run (decide.yml). The factory never waits for a human: when a ticket is stuck, `escalate`
# (lib.sh) posts a decision request and dispatches this workflow. The Tech Lead decides code and process
# questions, the BA decides flow, docs, design, UI/UX and copy. The owner reads decisions in the daily report.
#   decide.sh collect - write the agent's context to .factory/ (ticket, request, PR, history of decisions)
#   decide.sh apply   - post the decision and resume, close or hand the ticket over to the other decider
# Env: ISSUE, DECIDER (tech-lead|ba); apply also OUTCOME (ok|paused|failed).
# shellcheck source=scripts/factory/lib.sh
source "$(dirname "$0")/lib.sh"

who_of() { [[ "$1" == ba ]] && echo "BA" || echo "Tech Lead"; }

last_request_is_handoff() {
  gh api --paginate "repos/$GH_REPO/issues/$1/comments?per_page=100" \
    --jq '.[] | .body | select(contains("<!-- factory:decision-request ")) | contains("<!-- factory:handoff -->")' |
    tail -n1 | grep -qx true
}

decision_count() {
  gh api --paginate "repos/$GH_REPO/issues/$1/comments?per_page=100" \
    --jq '.[] | select(.body | contains("<!-- factory:decision ")) | .id' | wc -l | tr -d ' '
}

collect() {
  : "${ISSUE:?}" "${DECIDER:?}"
  mkdir -p .factory
  gh issue view "$ISSUE" --comments >.factory/issue.md
  local pr n
  pr="$(pr_for_issue "$ISSUE")"
  if [[ -n "$pr" ]]; then
    pr_conversation "$pr" >.factory/pr-conversation.md
    gh pr diff "$pr" >.factory/pr.diff || true
  fi
  n="$(decision_count "$ISSUE")"
  jq -n --arg issue "$ISSUE" --arg decider "$DECIDER" --arg pr "$pr" --argjson decisions "$n" \
    --argjson max "${MAX_DECISIONS_PER_TICKET:-4}" --arg status "$(current_status "$ISSUE")" \
    '{issue: ($issue|tonumber), decider: $decider, pr: (if $pr == "" then null else ($pr|tonumber) end),
      status: $status, earlier_decisions: $decisions, final: ($decisions >= $max)}' >.factory/input.json
  set_output pr "$pr"
}

# Put the ticket back into the flow it was in when it got stuck.
resume_ticket() {
  local issue="$1" status role pr
  status="$(current_status "$issue")"
  role="$(role_of_issue "$issue")"
  case "$status" in
    status:in-progress | status:changes-requested | status:needs-rebase)
      if [[ -z "$role" ]]; then
        set_status "$issue" status:ready
        kick_assign
        return 0
      fi
      local reason=assigned
      [[ "$status" == status:changes-requested ]] && reason=changes-requested
      [[ "$status" == status:needs-rebase ]] && reason=rebase
      dispatch dev.yml -f issue="$issue" -f role="$role" -f reason="$reason"
      ;;
    status:review)
      pr="$(pr_for_issue "$issue")"
      if [[ -n "$pr" ]]; then
        dispatch tech-lead-review.yml -f pr="$pr"
      elif [[ -n "$role" ]]; then
        dispatch dev.yml -f issue="$issue" -f role="$role" -f reason=assigned
      fi
      ;;
    status:triage) dispatch tech-lead-triage.yml ;;
    status:testing) dispatch tester.yml ;;
    *) kick_assign ;;
  esac
}

close_ticket() {
  local issue="$1" pr role
  pr="$(pr_for_issue "$issue")"
  role="$(role_of_issue "$issue")"
  if [[ -n "$pr" ]]; then
    gh pr close "$pr" --comment "Closed by a factory decision on #$issue." >/dev/null || true
  fi
  clear_status "$issue"
  if [[ -n "$role" ]]; then gh issue edit "$issue" --remove-label "agent:$role" >/dev/null; fi
  gh issue close "$issue" --reason "not planned" >/dev/null
  if [[ -n "$role" ]]; then dev_next "$role" || log "could not start the next ticket of $role"; fi
  kick_assign
}

apply() {
  : "${ISSUE:?}" "${DECIDER:?}" "${OUTCOME:?}"
  case "$OUTCOME" in
    paused) return 0 ;; # the resume sweep dispatches the decision again
    failed)
      local n
      n="$(counter_inc "$ISSUE" decide-failure ":warning: $(who_of "$DECIDER") decision run failed ([run]($RUN_URL)).")"
      if ((n > 2)); then
        # Never stall: after repeated failures the ticket simply continues where it was.
        comment "$ISSUE" "<!-- factory:decision $DECIDER -->
:white_check_mark: **Decision ($(who_of "$DECIDER")):** the decision run failed $n times; the ticket continues unchanged. ([run]($RUN_URL))"
        resume_ticket "$ISSUE"
      fi
      exit 1
      ;;
  esac
  local action decision other
  action="$(result_get .action)"
  decision="$(result_get .decision)"
  if [[ -z "$decision" || ! "$action" =~ ^(resume|close|handoff)$ ]]; then
    record_failure "$ISSUE" "$(who_of "$DECIDER") decision (invalid result)"
    exit 1
  fi
  if [[ "$action" == handoff ]]; then
    [[ "$DECIDER" == ba ]] && other=tech-lead || other=ba
    # One hand-off per request: a request that is itself a hand-off cannot be handed back ("resume").
    if ! last_request_is_handoff "$ISSUE"; then
      escalate "$ISSUE" "<!-- factory:handoff -->Handed over by the $(who_of "$DECIDER"): $decision" "$other"
      return 0
    fi
    action=resume
  fi
  comment "$ISSUE" "<!-- factory:decision $DECIDER -->
:white_check_mark: **Decision ($(who_of "$DECIDER")):** $decision

Action: \`$action\`. ([run]($RUN_URL))"
  notice "#$ISSUE decided by the $(who_of "$DECIDER"): $action"
  case "$action" in
    resume) resume_ticket "$ISSUE" ;;
    close) close_ticket "$ISSUE" ;;
  esac
}

case "${1:-}" in
  collect) collect ;;
  apply) apply ;;
  *)
    echo "usage: $0 collect|apply" >&2
    exit 2
    ;;
esac
