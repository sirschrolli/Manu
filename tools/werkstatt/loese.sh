#!/usr/bin/env bash
# loese.sh WAHL DATEI… – löst alle Streitstellen dieser Dateien auf dieselbe Weise (a: Hauptzweig, b: Zweig, ab: beide) und merkt sie vor (Pfade ab der Wurzel des Repos)
mkdir -p /tmp/ab; W=$1; shift
for F in "$@"; do python3 /home/claude/werk/tools/loesen.py "$F" "$W" && bash /home/claude/werk/tools/setze.sh "$F" "/tmp/ab/geloest_$(echo "$F" | tr / _)"; done
