#!/usr/bin/env bash
# Tests e2e-parts.py: every flow runs in exactly one part, and a part without a result never looks like a pass.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../../.." && pwd)"
PY="${PYTHON:-python3}"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
fails=0

check() { # check <name> <expected> <actual>
  if [[ "$2" == "$3" ]]; then echo "ok    $1"; else
    echo "FAIL  $1: expected '$2', got '$3'"
    fails=$((fails + 1))
  fi
}
parts() { "$PY" "$ROOT/scripts/factory/e2e-parts.py" "$@"; }
names() { (cd "$1" && printf '%s\n' *.yaml) | sort; }
report() { # report <part> <flow> [failure message]
  mkdir -p "$TMP/in/part-$1/shots"
  echo "$2" >"$TMP/in/part-$1/shots/$2.png"
  local inner=""
  if [[ -n "${3:-}" ]]; then inner="<failure>$3</failure>"; fi
  echo "<testsuites><testsuite><testcase name=\"$2\">$inner</testcase></testsuite></testsuites>" >"$TMP/in/part-$1/report.xml"
}

# The workflow and its matrix agree on the number of parts.
total="$(sed -n 's/^  E2E_PARTS: //p' "$ROOT/.github/workflows/e2e.yml")"
matrix="$(sed -n 's/^ *part: \[\(.*\)\]$/\1/p' "$ROOT/.github/workflows/e2e.yml")"
check "matrix matches E2E_PARTS" "$(seq -s ', ' 1 "$total")" "$matrix"

# keep: together the parts hold every flow once, and the subflows stay.
: >"$TMP/all"
for n in $(seq "$total"); do
  cp -r "$ROOT/.maestro" "$TMP/flows-$n"
  parts keep "$n" "$total" "$TMP/flows-$n" >/dev/null
  names "$TMP/flows-$n" >>"$TMP/all"
  check "part $n keeps the subflows" yes "$([[ -f "$TMP/flows-$n/subflows/reset-state.yaml" ]] && echo yes || echo no)"
done
check "every flow is in exactly one part" "$(names "$ROOT/.maestro")" "$(sort "$TMP/all")"

# merge: all parts reported.
report 1 tabs
report 2 glossary "Save is hidden"
report 3 history
check "merge counts" "2 passed, 1 failed glossary" "$(parts merge 3 "$TMP/in" "$TMP/out1")"
check "merge keeps screenshots of all parts" 3 "$(find "$TMP/out1" -name '*.png' | wc -l | tr -d ' ')"

# merge: one part never wrote a report.
rm "$TMP/in/part-3/report.xml"
check "a missing part is a failure" "1 passed, 2 failed glossary e2e-part-3" "$(parts merge 3 "$TMP/in" "$TMP/out2")"

# merge: nothing ran, so there is no report.xml (e2e-report.sh and the Tester rely on that).
parts merge 3 "$TMP/none" "$TMP/out3" >/dev/null
check "no report when nothing ran" no "$([[ -f "$TMP/out3/report.xml" ]] && echo yes || echo no)"

# Every flow resets the app itself: that is what makes the split safe.
bad=""
for flow in "$ROOT"/.maestro/*.yaml; do
  grep -q "subflows/reset-state.yaml\|clearState" "$flow" || bad+="$(basename "$flow") "
done
check "every flow starts from a clean app" "" "$bad"

if ((fails > 0)); then
  echo "$fails test(s) failed"
  exit 1
fi
echo "All E2E split tests passed"
