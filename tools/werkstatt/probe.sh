#!/usr/bin/env bash
# probe.sh NAME ARBEITSORDNER PROBEN [SEKUNDEN] – baut aus ARBEITSORDNER/bedrock mit dem Grundpaket nur Scripts, Texte und diese Proben (Komma) und lässt sie in der Cloud laufen.
#   SAMEN=4711 davor: anderer Weltsamen. Wartet bis zum Ende; Protokoll: bds/NAME.log, Zusammenfassung am Schluss.
set -uo pipefail
export PYTHONDONTWRITEBYTECODE=1 KAW_JAVA=${KAW_JAVA:-/home/claude/manu}
S=/home/claude/werk; NAME=${1:?Name}; Q=$(realpath "${2:?Arbeitsordner}"); PROBEN=${3:?Proben}; ZEIT=${4:-600}; O=/tmp/gesamt/$NAME; mkdir -p /tmp/gesamt
( cd "$Q/bedrock" && nice python3 tools/build.py "$O" --grund "${GRUND:-$S/bau/grund}" --ohne-ton --nur keiner --proben "$PROBEN" ) > "$O.bau" 2>&1 || { echo "Bau gescheitert"; tail -5 "$O.bau"; exit 1; }
BETA=1 SAMEN=${SAMEN:-7} bash "$S/tools/bds_cloud.sh" "$NAME" "$O" "$ZEIT" > "$O.lauf" 2>&1
bash "$S/tools/rote.sh" "$NAME" 12
