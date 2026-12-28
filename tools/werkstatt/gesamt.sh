#!/usr/bin/env bash
# gesamt.sh NAME GRUPPEN [SAMEN] [QUELLE] – ein Gesamtlauf: alle Proben aus QUELLE/bedrock (sonst der Hauptzweig, wie er jetzt ist), auf GRUPPEN Server in der Cloud verteilt, etwa gleich lang.
#   NUR=a,b,c davor: nur diese Dateien. GRUND=ORDNER: anderes Grundpaket als bau/grund.
# Gebaut wird nach /tmp/gesamt/NAMEi, das Protokoll liegt in bds/NAMEi.log. Zusammenfassen: tools/rote.sh NAME
set -uo pipefail
export PYTHONDONTWRITEBYTECODE=1 KAW_JAVA=${KAW_JAVA:-/home/claude/manu}
S=/home/claude/werk; NAME=${1:?Name}; N=${2:?Zahl der Gruppen}; SAMEN=${3:-7}; Q=${4:-$S/agenten/lauf_$NAME}/bedrock; GRUND=${GRUND:-$S/bau/grund}
# (ein eigener, fester Stand: Im Hauptzweig kann mitten im Bauen gerade etwas geholt werden – so gingen am 28.12. neun Gruppen verloren)
[ -n "${4:-}" ] || [ -d "${Q%/bedrock}" ] || git -C /home/claude/manu worktree add -q --detach "${Q%/bedrock}" phase-1-grundprojekt || exit 2
Z=/tmp/gesamt; mkdir -p "$Z"
mapfile -t GRUPPE < <(python3 "$S/tools/verteilen.py" "$Q/bp/scripts/tests" "$N" ${NUR:+--nur=$NUR} $(ls "$S"/bds/voll*.log 2>/dev/null) 2> "$Z/$NAME.dauern")
[ "${#GRUPPE[@]}" -gt 0 ] || { echo "keine Gruppen"; exit 2; }
echo "${#GRUPPE[@]} Gruppen, längste $(sort -rn "$Z/$NAME.dauern" | head -1)"
for i in "${!GRUPPE[@]}"; do
  O=$Z/$NAME$i
  ( cd "$Q" && nice python3 tools/build.py "$O" --grund "$GRUND" --ohne-ton --nur keiner --proben "${GRUPPE[$i]}" ) > "$O.bau" 2>&1 || { echo "$NAME$i: Bau gescheitert: $(tail -1 "$O.bau" | cut -c1-200)"; continue; }
  # (jede Gruppe wartet in einem eigenen Prozess auf ihr Protokoll; danach wird ihr Ordner nicht mehr gebraucht)
  ( BETA=1 SAMEN=$SAMEN nohup nice bash "$S/tools/bds_cloud.sh" "$NAME$i" "$O" 1300 > "$O.lauf" 2>&1 & )
  # (erst weiter, wenn sie hochgeladen ist: Sonst liegen hundert Megabyte je Gruppe zugleich im Speicher)
  for _ in $(seq 1 90); do git -C "$S/ci-tools" log -1 --format=%s 2>/dev/null | grep -q "Bedrock-Probe $NAME$i " && break; sleep 1; done
  echo "$(date +%H:%M:%S) $NAME$i unterwegs"
done
