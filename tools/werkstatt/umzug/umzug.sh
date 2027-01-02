#!/usr/bin/env bash
# Umzugsprobe (läuft in der Cloud, im Ordner der Mod): Die alte Fassung ALT baut eine Welt mit allem, was man haben kann (AlteWelt.java.txt), die neue öffnet sie und sieht sich um
# (client/dev/MovedWorldShowcase), vergleich.py sagt, was dabei verlorenging. Aufruf von hier:
#   DATEN=1 BEFEHL='bash tools/werkstatt/umzug/umzug.sh' SICHT=8 tools/werkstatt/java_cloud.sh NAME "" ""      (Bilder: bilder_java/NAME/alt_*.jpg und umzug_*.jpg)
set -uo pipefail
ALT=${ALT:-34794527f6202c6659f587df319a6bf1fcb14813}; W=$(pwd); U=$W/tools/werkstatt/umzug; D=src/main/java/io/github/sirschrolli/kingdomsatwar/client/dev
mkdir -p /tmp/bilder
sudo apt-get install -y -q xvfb libgl1-mesa-dri libglx-mesa0 libegl1 mesa-vulkan-drivers imagemagick > /tmp/apt.log 2>&1 || tail -3 /tmp/apt.log
git fetch -q --depth=1 origin "$ALT" && git worktree add -q --detach ../alt FETCH_HEAD || { echo "Die alte Fassung ließ sich nicht holen"; exit 1; }
cp "$U/AlteWelt.java.txt" "../alt/$D/OldWorldShowcase.java"
python3 - "../alt/$D/Showcase.java" <<'P'
import sys
from pathlib import Path
p = Path(sys.argv[1]); t = p.read_text(encoding='utf-8'); m = '                case "bedrock" -> BedrockExport.export(steps, "");\n'
assert t.count(m) == 1
p.write_text(t.replace(m, '                case "altwelt_terrain" -> OldWorldShowcase.build(steps);\n' + m), encoding='utf-8')
P
spiel() {   # ORDNER PROTOKOLL OPTIONEN: eine Runde Spiel; hängt es nach dem Ende, wird es nach zwei Minuten abgebrochen (gespeichert ist dann schon)
  mkdir -p "$1/run"
  printf '%s\n' onboardAccessibility:false tutorialStep:none narrator:0 skipMultiplayerWarning:true joinedFirstServer:true "renderDistance:8" simulationDistance:6 guiScale:2 \
    maxFps:260 enableVsync:false pauseOnLostFocus:false overrideWidth:1280 overrideHeight:720 soundCategory_master:0.0 lang:de_de > "$1/run/options.txt"
  ( while sleep 5; do grep -aq "Fertig, beende das Spiel" "$2" 2>/dev/null || continue; sleep 120; for P in $(jps -l | grep -vi "gradle\|jps" | awk '{print $1}'); do kill -9 "$P"; done; break; done ) & local ENDET=$!
  ( cd "$1" && JAVA_TOOL_OPTIONS="$3" LIBGL_ALWAYS_SOFTWARE=1 timeout 1800 xvfb-run -a -s "-screen 0 1280x720x24" ./gradlew runClient --console=plain > "$2" 2>&1 )
  echo "SPIEL $1: $?"; kill "$ENDET" 2>/dev/null
  echo "Start: $(grep -aoE "^\[[0-9:]+\]" "$2" | head -1), Titelbild: $(grep -a "Erzeuge Welt\|Öffne die alte" "$2" | grep -aoE "^\[[0-9:]+\]" | head -1)"
  grep -a "\[Showcase\]" "$2" | grep -a "Umzug\|alte Welt\|Erzeuge\|Fertig" | sed -E 's/^\[([0-9:]+)\] \[[^]]*\] \[[^]]*\]: \[Showcase\] /\1 /' | cut -c1-260 | head -90
  for f in "$1"/run/crash-reports/*.txt; do
    [ -e "$f" ] || continue
    echo "-- ABSTURZ $(basename "$f")"; grep -aE "^Description|Exception|^	at |Entity Type|Entity Name|Entity's Exact" "$f" | grep -avE "	at (java|com.mojang.datafixers|org.spongepowered)" | cut -c1-220 | head -34; mv "$f" /tmp/
  done
  echo "-- Fehler und Warnungen in $1"
  grep -aE "ERROR|FATAL|Exception|Caused by|Unknown registry|Skipping|Missing|Failed to|unbekannt" "$2" | grep -avE "Showcase\] Übersetzung|narrator|OpenAL|libflite|Realms|authlib|oshi" | sed -E 's/^\[[0-9:]+\] //; s/[0-9a-f]{8}-[0-9a-f-]{27}/UUID/g; s/-?[0-9]+(\.[0-9]+)?/N/g' | cut -c1-230 | sort | uniq -c | sort -rn | head -40
}
( cd ../alt && ./gradlew runData --console=plain > /tmp/alt_daten.log 2>&1; echo "ALT DATEN $?" ); grep -aE "\.java:[0-9]+: (error|Fehler)|went wrong" -A3 /tmp/alt_daten.log | cut -c1-240 | head -40
spiel ../alt /tmp/alt.log "-Dkingdomsatwar.showcase=altwelt_terrain"
[ -d ../alt/run/saves/Showcase ] || { echo "Es gibt keine alte Welt"; tail -20 /tmp/alt.log | cut -c1-200; exit 1; }
rm -rf run/saves/Showcase; mkdir -p run/saves; cp -r ../alt/run/saves/Showcase ../weltA; cp -r ../weltA run/saves/Showcase
echo "Weltordner: $(du -sh ../weltA | cut -f1), $(ls ../weltA | tr '\n' ' ')"
spiel . /tmp/neu.log "-Dkingdomsatwar.showcase=umzug_terrain -Dkingdomsatwar.altwelt=Showcase"
echo "Weltordner danach: $(du -sh run/saves/Showcase | cut -f1), $(ls run/saves/Showcase | tr '\n' ' ')"
echo "== VERGLEICH"
python3 -I "$U/vergleich.py" ../weltA run/saves/Showcase 2>&1
for f in ../alt/run/screenshots/*.png run/screenshots/*.png; do [ -e "$f" ] && convert "$f" -resize 960x -quality 82 "/tmp/bilder/$(basename "$f" .png).jpg"; done
echo "UMZUG ENDET"
