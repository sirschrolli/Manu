#!/usr/bin/env bash
# ausliefern.sh VERSION SCHRITT [ALT.mcaddon] – eine Fassung des Bedrock-Addons fertig machen. Schritte in dieser Reihenfolge:
#   bau         baut den Hauptzweig in einem eigenen Arbeitsordner (agenten/auslieferung) nach bau/VERSION und packt ihn; danach check.py
#   formeln     Mojangs Server liest alle Formeln und Bewegungen des Ressourcenpakets (Cloud, zwei Minuten)
#   umzug       geht beim Wechsel von ALT.mcaddon auf diese Fassung etwas verloren? (Cloud, Samen 7 und 4711)
#   bereit      legt das .mcaddon nach ausgabe/bedrock-VERSION, mit „Addon“ im Namen (so vom Nutzer festgelegt, siehe CLAUDE.md)
#   festhalten  schreibt die Kennungen in tools/kaw/ids.json des Hauptzweigs (erst NACH dem Ausliefern; danach festschreiben)
# Was sich gegen die letzte Fassung wirklich ändert: paketvergleich.py ALT.mcaddon NEU.mcaddon
set -uo pipefail
export PYTHONDONTWRITEBYTECODE=1 PYTHONHASHSEED=0   # (fester Zufall: gleiche Quellen, gleiches Paket)
S=/home/claude/werk; V=${1:?Version}; SCHRITT=${2:?Schritt}; A=$S/agenten/auslieferung; Z=$S/bau/$V; T=$A/bedrock/tools
case $SCHRITT in
  bau)
    git -C /home/claude/manu worktree prune
    if [ -d "$A" ]; then git -C "$A" reset -q --hard phase-1-grundprojekt; else git -C /home/claude/manu worktree add -q --detach "$A" phase-1-grundprojekt; fi
    git -C "$A" log --oneline -1 | cat
    ( cd "$A/bedrock" && nice python3 tools/build.py "$Z" --packen "$V" ) > "$Z.log" 2>&1; echo "Bau: $?"; tail -4 "$Z.log" | cut -c1-300
    ( cd "$A/bedrock" && nice python3 tools/check.py "$Z" --kurz ) > "$Z.check" 2>&1; echo "check.py: $?"; tail -12 "$Z.check" | cut -c1-300;;
  formeln)
    F=/tmp/gesamt/formeln_$V; python3 "$T/formelprobe.py" "$Z" "$F" && bash "$S/tools/bds_cloud.sh" "formeln_${V//./_}" "$F" 90 > "$F.lauf" 2>&1
    python3 "$T/formelprobe.py" --lesen "$S/bds/formeln_${V//./_}.log" "$F"; echo "Formeln: $?";;
  umzug)
    ( cd "$A/bedrock" && bash tools/umzug.sh "${3:?ALT.mcaddon}" "$Z" ); echo "Umzug: $?";;
  bereit)
    # (genau dieser Name: Lag vom Vortag noch ein Paket mit anderem Namen daneben, ginge sonst das alte hinaus)
    O=$S/ausgabe/bedrock-$V; N=KingdomsAtWar-Bedrock-Addon-$V.mcaddon; [ -s "$Z/$N" ] || { echo "fehlt: $Z/$N"; exit 1; }
    mkdir -p "$O"; cp "$Z/$N" "$O/$N" && ls -la --time-style=long-iso "$O" | cut -c20-;;
  festhalten)
    ( cd /home/claude/manu/bedrock && python3 tools/ids.py "$Z" --festhalten "$V" ); git -C /home/claude/manu status --short | head -5;;
  *) echo "Schritte: bau formeln umzug bereit festhalten"; exit 2;;
esac
