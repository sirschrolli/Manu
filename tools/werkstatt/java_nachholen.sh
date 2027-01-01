#!/usr/bin/env bash
# java_nachholen.sh NAME LAUF – holt das Ergebnis einer Java-Probe, auf die java_cloud.sh nicht mehr wartet (etwa nach einem Neustart der Umgebung):
#   wartet, bis der Lauf fertig ist, legt das Protokoll nach bds/NAME.java.log und Bilder und Filme nach bilder_java/NAME/.
set -uo pipefail
S=/home/claude/werk; NAME=${1:?Name}; LAUF=${2:?Laufnummer}; L=$S/bds/$NAME.java.log
for _ in $(seq 1 "${GEDULD:-400}"); do
  Z=$(gh api "repos/sirschrolli/Manu/actions/runs/$LAUF" --jq '"\(.status) \(.conclusion)"' 2>/dev/null)
  [ "${Z%% *}" = completed ] && break; sleep 10
done
JOB=$(gh api "repos/sirschrolli/Manu/actions/runs/$LAUF/jobs" --jq '.jobs[0].id')
for _ in 1 2 3 4 5 6; do
  gh api "repos/sirschrolli/Manu/actions/jobs/$JOB/logs" 2>/dev/null | LC_ALL=C sed -E 's/^\xEF\xBB\xBF//; s/^[0-9-]+T[0-9:.]+Z ?//' > "$L"; [ -s "$L" ] && break; sleep 10
done
python3 -I "$(dirname "$0")/probe_auspacken.py" "$L" "$S/bilder_java/$NAME"
echo "fertig: $LAUF $Z"
