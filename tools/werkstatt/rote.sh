#!/usr/bin/env bash
# rote.sh NAME – fasst einen Lauf zusammen (bds/NAME.log, oder einen Gesamtlauf bds/NAME0.log …): wie viele Proben, wie viele gut, und jede Zeile, die nicht gut ist
set -uo pipefail
S=/home/claude/werk; NAME=${1:?Name}; cd "$S/bds" || exit 2
if [ -f "$NAME.log" ]; then L=$NAME.log; else L=$(ls "$NAME"[0-9]*.log 2>/dev/null | sort -V); fi; [ -n "$L" ] || { echo "keine Protokolle zu $NAME"; exit 2; }
for f in $L; do
  [ -s "$f" ] || { echo "LEER: $f"; continue; }
  grep -aq "PROBEN ENDE" "$f" || echo "OHNE ENDE: $f (letzte Zeile: $(grep -a "KAW" "$f" | tail -1 | cut -c1-140))"
done
echo "Proben: $(cat $L | grep -acE "PROBE .*: [0-9]+ gut, [0-9]+ schlecht"), einzelne Prüfungen gut: $(cat $L | grep -aoE "PROBE .*: [0-9]+ gut" | grep -oE "[0-9]+ gut" | awk '{s+=$1} END {print s}')"
echo "--- rot"; grep -aE "PROBE .*: [0-9]+ gut, [1-9][0-9]* schlecht" $L | sed -E 's/\[20[0-9-]+ ([0-9:]+) [A-Z]+\] \[Scripting\] \[KAW\]/\1/' | cut -c1-170
echo "--- Fehlerzeilen (ohne die der Proben)"; grep -ahE "ERROR|Fehler in|TEXT FEHLT|Watchdog|\[KAW\] TOT Probe" $L | sed -E 's/\[20[0-9-]+ [0-9:]+ ([A-Z]+)\]/\1/' | sort | uniq -c | sort -rn | cut -c1-200 | head -${2:-25}
