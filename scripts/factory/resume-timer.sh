#!/usr/bin/env bash
# Wakes the factory up right after a Claude usage-limit reset.
# GitHub's cron is best effort and can skip the 30-minute resume sweep for hours, so a paused run
# must not rely on it. When a run is paused, classify-run.sh calls `schedule` with the limit message:
# it works out when the limit resets and dispatches resume-timer.yml, which sleeps until then and
# dispatches tech-lead-assign.yml (the resume sweep). One timer at a time is enough.
#
#   resume-timer.sh resume-at "<limit message>"   # print the epoch second to resume at
#   resume-timer.sh schedule "<limit message>"    # dispatch resume-timer.yml unless one is active
#   resume-timer.sh after <minutes>                # same, to wake the sweep <minutes> from now (retry a failed run)
#
# Env: RESUME_TIMER_MARGIN_MINUTES (default 3), RESUME_TIMER_FALLBACK_MINUTES (default 60),
#      NOW (epoch override, for tests), GH_TOKEN + GH_REPO for `schedule`, FACTORY_REF (default dev).
set -euo pipefail

margin=$((${RESUME_TIMER_MARGIN_MINUTES:-3} * 60))
fallback=$((${RESUME_TIMER_FALLBACK_MINUTES:-60} * 60))

# The limit message looks like "You've hit your 5-hour limit · resets 5:10am (UTC)" or, for a longer
# limit, "resets Dec 12, 5am (UTC)". Without a usable time, resume after the fallback delay.
resume_at() {
  local msg="$1" now when spec
  now="${NOW:-$(date -u +%s)}"
  spec="$(grep -oiE 'resets? (at )?[^()]*\((UTC|GMT)\)' <<<"$msg" | head -n1 |
    sed -E 's/^resets? (at )?//I; s/\((UTC|GMT)\)//I; s/,//g; s/[[:space:]]+$//' || true)"
  when=""
  if [[ "$spec" =~ ^[A-Za-z]{3}[a-z]*[[:space:]]+[0-9]{1,2}[[:space:]]+(.+)$ ]]; then
    # "Dec 12 5am": a date without a year. If it is long past, it means next year.
    local year
    year="$(date -u -d "@$now" +%Y)"
    when="$(date -u -d "${spec% *} $year ${BASH_REMATCH[1]}" +%s 2>/dev/null || true)"
    if [[ -n "$when" ]] && ((when < now - 86400)); then
      when="$(date -u -d "${spec% *} $((year + 1)) ${BASH_REMATCH[1]}" +%s 2>/dev/null || true)"
    fi
  elif [[ -n "$spec" ]]; then
    # "5:10am": a bare time today, or tomorrow if it already passed.
    when="$(date -u -d "$(date -u -d "@$now" +%F) $spec" +%s 2>/dev/null || true)"
    if [[ -n "$when" ]] && ((when <= now)); then when=$((when + 86400)); fi
  fi
  if [[ -n "$when" ]]; then
    echo $((when + margin))
  else
    echo $((now + fallback))
  fi
}

schedule() {
  start_timer "$(resume_at "$1")"
}

start_timer() {
  local at="$1" active
  active="$(gh run list --workflow resume-timer.yml --limit 20 --json status \
    --jq '[.[] | select(.status != "completed")] | length' 2>/dev/null || echo 0)"
  if ((active > 0)); then
    echo "A resume timer is already waiting; not starting another."
    return 0
  fi
  gh workflow run resume-timer.yml --ref "${FACTORY_REF:-dev}" -f resume_at="$at"
  echo "Resume timer set for $(date -u -d "@$at" '+%F %H:%M UTC')."
}

case "${1:-}" in
  resume-at) resume_at "${2:-}" ;;
  schedule) schedule "${2:-}" ;;
  after)
    [[ "${2:-}" =~ ^[0-9]+$ ]] || {
      echo "usage: $0 after <minutes>" >&2
      exit 2
    }
    start_timer $((${NOW:-$(date -u +%s)} + $2 * 60))
    ;;
  *)
    echo "usage: $0 resume-at|schedule <limit message> | after <minutes>" >&2
    exit 2
    ;;
esac
