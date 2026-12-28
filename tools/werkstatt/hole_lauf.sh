#!/usr/bin/env bash
# hole_lauf.sh NAME… – holt das Protokoll des jüngsten Laufs „Bedrock-Probe NAME …“ von GitHub nach /home/claude/werk/bds/NAME.log (auch, wenn der Rechner
# zwischendurch neu gestartet ist)
set -uo pipefail
S=/home/claude/werk; mkdir -p $S/bds; L=$(mktemp)
for p in 1 2 3; do gh api "repos/sirschrolli/Manu/actions/runs?branch=ci/dev-tools&per_page=100&page=$p" --jq '.workflow_runs[] | select(.name=="Bedrock") | "\(.id) \(.status) \(.head_commit.message | split("\n")[0])"'; done > "$L" 2>/dev/null
for N in "$@"; do
  Z=$(grep -m1 -E "Bedrock-Probe $N( |$)" "$L"); [ -n "$Z" ] || { echo "$N: kein Lauf"; continue; }
  set -- $Z; [ "$2" = completed ] || { echo "$N: $2"; continue; }
  J=$(gh api "repos/sirschrolli/Manu/actions/runs/$1/jobs" --jq '.jobs[0].id')
  gh api "repos/sirschrolli/Manu/actions/jobs/$J/logs" 2>/dev/null | cut -c30- | sed -n '/PROBE BEGINNT/,/PROBE ENDET/p' | grep -av "^##\[" > "$S/bds/$N.log"
  echo "$N: $(grep -ac . "$S/bds/$N.log") Zeilen"
done
rm -f "$L"
