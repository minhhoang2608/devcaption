#!/usr/bin/env bash
# Temporary: runs triage collect with a fixed issue list; comments come from the real, public tickets.
set -euo pipefail
T="$(mktemp -d)"; REAL="$(command -v gh)"; export REAL T RUNNER_TEMP="$T" GH_REPO=minhhoang2608/devcaption
SRC="$PWD/scripts/factory/triage.sh"; mkdir "$T/bin"
cat >"$T/bin/gh" <<'G'
#!/usr/bin/env bash
if [[ "$1 $2" == "issue list" ]]; then
  while [[ $# -gt 0 ]]; do if [[ "$1" == --jq ]]; then jq -c "$2" "$T/list.json"; fi; shift; done
elif [[ "$1" == api ]]; then exec "$REAL" "$@"
else echo "unexpected gh $*" >&2; exit 9; fi
G
chmod +x "$T/bin/gh"; export PATH="$T/bin:$PATH"; cd "$T"
echo '[{"number":552,"title":"a \"q\"","body":"b\nc","labels":[{"name":"priority:p2"}]},{"number":543,"title":"t","body":"x","labels":[{"name":"priority:p1"}]}]' >list.json
bash "$SRC" collect
jq -e '[.[].number] == [543,552]' .factory/input.json && echo "PASS order"
jq -e '.[0].decisions == [] and .[0].body == "x"' .factory/input.json && echo "PASS no decision"
jq -e '(.[1].decisions | length) >= 2 and (.[1].decisions | all(contains("factory:decision ba"))) and .[1].title == "a \"q\"" and .[1].body == "b\nc"' .factory/input.json && echo "PASS decisions included"
echo '[]' >list.json; bash "$SRC" collect; jq -e '. == []' .factory/input.json && echo "PASS empty"
