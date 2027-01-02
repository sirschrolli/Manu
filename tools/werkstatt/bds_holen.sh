#!/usr/bin/env bash
# bds_holen.sh LAUF NAME – holt das Protokoll eines Bedrock-Laufs nach, dessen Wartender (bds_cloud.sh) abgebrochen ist (Rechner neu gestartet). Wartet, bis der Lauf fertig ist.
set -uo pipefail
S=/home/claude/werk; LAUF=${1:?Lauf}; NAME=${2:?Name}
for _ in $(seq 1 "${GEDULD:-180}"); do [ "$(gh run view "$LAUF" --repo sirschrolli/manu --json status -q .status 2>/dev/null)" = completed ] && break; sleep 10; done
JOB=$(gh api "repos/sirschrolli/Manu/actions/runs/$LAUF/jobs" --jq '.jobs[0].id')
for _ in 1 2 3 4 5 6 7 8; do
  gh api "repos/sirschrolli/Manu/actions/jobs/$JOB/logs" 2>/dev/null | cut -c30- | sed -n '/PROBE BEGINNT/,/PROBE ENDET/p' | grep -av "^##\[" > "$S/bds/$NAME.log"
  [ -s "$S/bds/$NAME.log" ] && break; sleep 6
done
grep -aqx "PROBE BEGINNT $NAME" "$S/bds/$NAME.log" && echo "geholt: $NAME" || echo "KEIN PROTOKOLL für $NAME"
