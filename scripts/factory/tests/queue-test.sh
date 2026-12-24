#!/usr/bin/env bash
# Tests for the Dev queues (dev_next, assign.sh, dev.sh route, bug_is_open) with a fake gh, so no network and
# no tokens. Needs bash and jq. Run: scripts/factory/tests/queue-test.sh
# jq programs use $ in single quotes, and the subshells that change or source things do so on purpose.
# shellcheck disable=SC2016,SC1090,SC1091,SC2030,SC2031
set -euo pipefail

BIN="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP/bin" "$TMP/work/.factory"
export STATE="$TMP/state.json" CALLS="$TMP/calls" GH_REPO=o/r GITHUB_RUN_ID=100 GITHUB_OUTPUT="$TMP/out"
export MAX_PARALLEL_DEVS=3 MAX_PRS_WAITING_PER_DEV=1 MAX_QUEUED_PER_DEV=1 MAX_DEV_RUNS_PER_DAY=100

# Fake gh: reads issues and runs from $STATE, logs every write to $CALLS.
cat >"$TMP/bin/gh" <<'GH'
#!/usr/bin/env bash
set -euo pipefail
full="$*" filter="." labels="[]" pos=()
while (($#)); do
  case "$1" in
    --jq) filter="$2"; shift 2 ;;
    --label) labels="$(jq -c --arg l "$2" '. + [$l]' <<<"$labels")"; shift 2 ;;
    --json | --limit | --state | --workflow | --reason | --comment | --body | --add-label | --remove-label | -f) shift 2 ;;
    --paginate) shift ;;
    *) pos+=("$1"); shift ;;
  esac
done
case "${pos[0]} ${pos[1]}" in
  "issue list")
    jq --argjson want "$labels" '[.issues[] | select(.state == "OPEN") | .labels |= map({name: .})
      | select(($want - [.labels[].name]) == [])]' "$STATE" | jq -r "$filter" ;;
  "issue view") jq --argjson n "${pos[2]}" '.issues[] | select(.number == $n) | .labels |= map({name: .})' "$STATE" | jq -r "$filter" ;;
  "run list") jq '.runs' "$STATE" | jq -r "$filter" ;;
  "pr list") echo '[]' | jq -r "$filter" ;;
  api\ *)
    n="$(sed -n 's#.*issues/\([0-9]*\)/comments.*#\1#p' <<<"${pos[1]}")"
    jq --argjson n "${n:-0}" '[.issues[] | select(.number == $n) | (.comments // [])[] | {id: 1, body: .}]' "$STATE" | jq -r "$filter" ;;
  *) echo "$full" >>"$CALLS" ;;
esac
GH
chmod +x "$TMP/bin/gh"
export PATH="$TMP/bin:$PATH"
cd "$TMP/work"

fails=0
state() { # <issues json> [runs json]
  jq -n --argjson i "$1" --argjson r "${2:-[]}" \
    '{issues: [$i[] | {state: "OPEN", body: "", title: "t", comments: []} + .], runs: $r}' >"$STATE"
  : >"$CALLS"
  : >"$GITHUB_OUTPUT"
}
check() { # <name> <expected> <actual>
  if [[ "$2" == "$3" ]]; then echo "ok   $1"; else
    echo "FAIL $1: expected '$2', got '$3'"
    fails=$((fails + 1))
  fi
}
started() { grep -oE 'dev\.yml .*issue=[0-9]+' "$CALLS" | grep -oE '[0-9]+$' | tr '\n' ' ' | sed 's/ $//' || true; }
next() { (source "$BIN/lib.sh" && dev_next dev-1) 2>/dev/null; }
Q='{"number":9,"labels":["agent:dev-1","status:ready","priority:p2"]}'
pr() { echo "{\"number\":$1,\"labels\":[\"agent:dev-1\",\"status:$2\"]}"; }

# --- dev_next ---
state "[$Q]"; next; check "idle Dev starts its queued ticket" 9 "$(started)"
state "[$(pr 1 review),$Q]"; next; check "one PR in review does not hold the Dev" 9 "$(started)"
state "[$(pr 1 review),$(pr 2 review),$Q]"; next; check "two PRs in review hold the Dev" "" "$(started)"
state "[$(pr 1 changes-requested),$Q]"; next; check "a PR that was sent back goes first" "" "$(started)"
state "[$(pr 1 needs-rebase),$Q]"; next; check "a rebase goes first" "" "$(started)"
state "[$Q]" '[{"databaseId":101,"status":"queued","displayTitle":"Dev #1 (dev-1 ci-failed)"}]'
next; check "a queued run holds the Dev" "" "$(started)"
state "[$Q]" '[{"databaseId":100,"status":"in_progress","displayTitle":"Dev #1 (dev-1 assigned)"}]'
next; check "the current run does not count" 9 "$(started)"
state "[$(pr 1 review),$Q]"; (MAX_PRS_WAITING_PER_DEV=0; export MAX_PRS_WAITING_PER_DEV; next)
check "limit 0 waits for the merge" "" "$(started)"
state '[{"number":9,"body":"Depends on #5","labels":["agent:dev-1","status:ready"]},{"number":5,"labels":["status:in-progress"]}]'
next; check "an unmet dependency holds the ticket" "" "$(started)"

# --- assign.sh collect / apply ---
free='{"number":20,"labels":["status:ready"]},{"number":21,"labels":["status:ready"]},{"number":22,"labels":["status:ready"]}'
slots() { jq -r '[.roles[].slots] | join(" ")' .factory/input.json; }
state "[$(pr 1 in-progress),{\"number\":2,\"labels\":[\"agent:dev-2\",\"status:in-progress\"]},{\"number\":3,\"labels\":[\"agent:dev-2\",\"status:ready\"]},$free]"
bash "$BIN/assign.sh" collect 2>/dev/null
check "slots: working 1, working+queued 0, idle 2" "1 0 2" "$(slots)"
check "assign runs when a slot is free" "needed=true" "$(cat "$GITHUB_OUTPUT")"
echo '{"assignments":[{"issue":20,"role":"dev-1"},{"issue":21,"role":"dev-1"},{"issue":22,"role":"dev-2"}]}' >.factory/result.json
OUTCOME=success bash "$BIN/assign.sh" apply 2>/dev/null
check "apply never exceeds the slots" "issue edit 20 --add-label agent:dev-1" "$(grep -- '--add-label agent:' "$CALLS" || true)"
busy='[]'
for d in 1 2 3; do
  busy="$(jq -c --argjson d "$d" '. + [{number: $d, labels: ["agent:dev-\($d)", "status:in-progress"]},
    {number: ($d + 10), labels: ["agent:dev-\($d)", "status:ready"]}]' <<<"$busy")"
done
state "$(jq -c ". + [$free]" <<<"$busy")"
bash "$BIN/assign.sh" collect 2>/dev/null
check "no Claude call without a free slot" "needed=false" "$(cat "$GITHUB_OUTPUT")"

# --- dev.sh route ---
route() { EVENT_NAME=workflow_dispatch IN_ISSUE=9 IN_ROLE=dev-1 IN_REASON="$1" bash "$BIN/dev.sh" route >/dev/null 2>&1; grep '^run=' "$GITHUB_OUTPUT"; }
twin='[{"databaseId":99,"status":"in_progress","displayTitle":"Dev #9 (dev-1 assigned)"}]'
state "[$Q]" "$twin"; check "a twin run is skipped" "run=false" "$(route assigned)"
state "[$Q]" "$twin"; check "a fix run is not a twin" "run=true" "$(route ci-failed)"
state "[$Q]" '[{"databaseId":101,"status":"queued","displayTitle":"Dev #9 (dev-1 assigned)"}]'
check "the first of two twins runs" "run=true" "$(route assigned)"
state "[$Q]" '[{"databaseId":99,"status":"in_progress","displayTitle":"Dev #91 (dev-1 assigned)"}]'
check "another ticket is not a twin" "run=true" "$(route assigned)"

# --- bug_is_open ---
open() { (source "$BIN/lib.sh" && if bug_is_open 7; then echo open; else echo closed; fi) 2>/dev/null; }
dup='{"number":7,"state":"CLOSED","labels":[],"comments":["<!-- factory:duplicate-of 8 -->\nmerged"]}'
state "[$dup,{\"number\":8,\"labels\":[]}]"; check "a merged bug is open while its target is" open "$(open)"
state "[$dup,{\"number\":8,\"state\":\"CLOSED\",\"labels\":[]}]"; check "and closed with its target" closed "$(open)"
state '[{"number":7,"state":"CLOSED","labels":[]}]'; check "a closed bug is closed" closed "$(open)"

((fails == 0)) || { echo "$fails test(s) failed"; exit 1; }
echo "all tests passed"
