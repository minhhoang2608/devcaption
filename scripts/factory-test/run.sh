#!/usr/bin/env bash
# Temporary check of the claude-duet reservation with a fake gh.
set -euo pipefail
T="$(mktemp -d)"; export T PATH="$T/bin:$PATH" GH_REPO=o/r; mkdir -p "$T/bin"
SRC="$PWD/scripts/factory/assign.sh"
cat >"$T/bin/gh" <<'G'
#!/usr/bin/env bash
# fixture: $T/issues.json = [{number,title,body,state,labels:[{name}]}]
label=(); expr=""; a=("$@")
for ((i=0;i<${#a[@]};i++)); do case "${a[i]}" in --label) label+=("${a[i+1]}");; --jq) expr="${a[i+1]}";; esac; done
case "$1 $2" in
  "issue list") f='[.[]|select(.state=="OPEN")]'; for l in "${label[@]}"; do f="$f|[.[]|select([.labels[].name]|index(\"$l\"))]"; done; jq "$f" "$T/issues.json" | jq -r "$expr";;
  "issue view") jq ".[]|select(.number==$3)" "$T/issues.json" | jq -r "$expr";;
  "api --paginate") echo '[]' | jq -r "$expr";;
  "workflow run") echo "WORKFLOW $*" >>"$T/calls";;
  "issue edit"|"issue comment") echo "$*" | head -1 >>"$T/calls";;
  "run list") :;;
  *) echo "unexpected gh $*" >&2; exit 9;;
esac
G
chmod +x "$T/bin/gh"; cd "$T"
mk() { jq -s '[.[]|{number:.[0],title:"t\(.[0])",state:"OPEN",body:(("x"*2000)+"\n"+.[2]),labels:[(.[1]|split(","))[]|{name:.}]}]' >issues.json; }
expect() { local got; got="$(jq -c '[.eligible[].number]|sort' .factory/input.json)"; [[ "$got" == "$2" ]] && echo "PASS $1 $got" || { echo "FAIL $1: got $got want $2"; exit 1; }; }
busy='[1,"status:in-progress,agent:dev-1",""][2,"status:review,agent:dev-2",""][3,"status:in-progress,agent:dev-3",""]'
echo "$busy"'[10,"status:ready,claude-duet",""][11,"status:ready",""]' | mk; bash "$SRC" collect 2>/dev/null; expect "busy devs keep duet tickets reserved" '[11]'
echo '[1,"status:in-progress,agent:dev-1",""][2,"status:review,agent:dev-2",""][10,"status:ready,claude-duet",""][12,"status:ready,claude-duet",""][11,"status:ready",""]' | mk; bash "$SRC" collect 2>/dev/null; expect "idle dev-3 takes the normal ticket" '[11]'
echo '[1,"status:in-progress,agent:dev-1",""][2,"status:review,agent:dev-2",""][10,"status:ready,claude-duet",""][12,"status:ready,claude-duet",""]' | mk; bash "$SRC" collect 2>/dev/null; expect "idle dev-3, nothing else: one duet ticket, highest number" '[12]'
echo '[10,"status:ready,claude-duet",""][12,"status:ready,claude-duet",""]' | mk; bash "$SRC" collect 2>/dev/null; expect "three idle devs, two duet tickets" '[10,12]'
echo '[1,"status:in-progress,agent:dev-1",""][2,"status:review,agent:dev-2",""][3,"status:ready,agent:dev-3",""][10,"status:ready,claude-duet",""]' | mk; bash "$SRC" collect 2>/dev/null; expect "startable queued ticket: not idle" '[]'
echo '[1,"status:in-progress,agent:dev-1",""][2,"status:review,agent:dev-2",""][3,"status:ready,agent:dev-3","Depends on #1"][10,"status:ready,claude-duet",""]' | mk; bash "$SRC" collect 2>/dev/null; expect "queue blocked by a dependency: idle" '[10]'
echo '[1,"status:in-progress,agent:dev-1",""][10,"status:ready,claude-duet","Depends on #1"][11,"status:ready","Depends on #1"]' | mk; bash "$SRC" collect 2>/dev/null; expect "unmet dependency at the end of a long body" '[]'
echo '[10,"status:in-progress,claude-duet,agent:claude-duet",""][12,"status:ready,claude-duet,agent:claude-duet",""]' | mk; bash "$SRC" collect 2>/dev/null; expect "taken by duet: never offered" '[]'
# apply: refuses a ticket Duet took meanwhile
echo '[10,"status:in-progress,claude-duet,agent:claude-duet",""][11,"status:ready",""]' | mk
echo '{"roles":[{"role":"dev-1","working":[],"in_review":[],"queued":[]}],"eligible":[{"number":10},{"number":11}]}' >.factory/input.json
echo '{"assignments":[{"issue":10,"role":"dev-1"},{"issue":11,"role":"dev-1"}]}' >.factory/result.json
: >calls; OUTCOME=ok bash "$SRC" apply 2>/dev/null; if grep -q "issue edit 10" calls; then echo FAIL; cat calls; exit 1; fi; grep -q "issue edit 11 --add-label agent:dev-1" calls && echo "PASS apply skips a ticket Duet took"
: >calls; bash -c 'source "$0"; dispatch dev.yml -f issue=1 -f role=claude-duet -f reason=rebase; dispatch dev.yml -f issue=1 -f role=dev-1 -f reason=rebase' "$(dirname "$SRC")/lib.sh" 2>/dev/null; [[ "$(grep -c WORKFLOW calls)" == 1 ]] && echo "PASS dispatch guard"
