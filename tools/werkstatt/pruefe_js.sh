#!/usr/bin/env bash
# pruefe_js.sh [ORDNER] – node --check über alle Scripts (nach jedem Übernehmen!): Ein doppelter Name in einer einzigen Datei, und im Spiel lädt kein Script.
D=${1:-/home/claude/manu/bedrock/bp/scripts}; cd "$D" || exit 2
N=0; B=0
while IFS= read -r F; do N=$((N+1)); node --check "$F" > /tmp/pruefe_js.txt 2>&1 || { B=$((B+1)); echo "FEHLER in $F"; grep -m2 -E "Error|\^" /tmp/pruefe_js.txt; }; done < <(find . -name '*.js' -not -path './generated/*' | sort)
echo "$N Dateien, $B Fehler"; [ $B = 0 ]
