#!/usr/bin/env bash
# Belastungsprobe (läuft in der Cloud, im Ordner der Mod): client/dev/TurmoilShowcase setzt jedes Wesen der Mod vor die Kamera, erst reglos, dann wach, dann alle durcheinander.
# NeoForge nimmt ein Wesen, das einen Fehler wirft, hier aus der Welt und schreibt den Bericht ins Protokoll, statt abzubrechen – so zeigt ein Lauf alle Fehler auf einmal. Aufruf von hier:
#   DATEN=1 BEFEHL='bash tools/werkstatt/umzug/getuemmel.sh' tools/werkstatt/java_cloud.sh NAME "" ""
set -uo pipefail
mkdir -p /tmp/bilder run
sudo apt-get install -y -q xvfb libgl1-mesa-dri libglx-mesa0 libegl1 mesa-vulkan-drivers imagemagick > /tmp/apt.log 2>&1 || tail -3 /tmp/apt.log

printf '%s\n' onboardAccessibility:false tutorialStep:none narrator:0 skipMultiplayerWarning:true joinedFirstServer:true renderDistance:6 simulationDistance:6 guiScale:2 \
  maxFps:30 enableVsync:false pauseOnLostFocus:false overrideWidth:1280 overrideHeight:720 soundCategory_master:0.0 lang:de_de > run/options.txt
( while sleep 5; do grep -aq "Fertig, beende das Spiel" /tmp/spiel.log 2>/dev/null || continue; sleep 60; for P in $(jps -l | grep -vi "gradle\|jps" | awk '{print $1}'); do kill -9 "$P"; done; break; done ) & ENDET=$!
JAVA_TOOL_OPTIONS="-Dkingdomsatwar.showcase=${SZENE:-getuemmel}" LIBGL_ALWAYS_SOFTWARE=1 timeout 2400 xvfb-run -a -s "-screen 0 1280x720x24" ./gradlew runClient --console=plain > /tmp/spiel.log 2>&1
echo "SPIEL $?"; kill "$ENDET" 2>/dev/null

kurz() { sed -E 's/^\[([0-9:]+)\] \[[^]]*\] \[[^]]*\]: (\[Showcase\] )?/\1 /' | cut -c1-260; }
grep -a "FEHLER .*×\|Getümmel überstanden\|ging hier nicht\|Fertig, beende" /tmp/spiel.log | kurz | head -120
echo "-- Ablauf"; grep -a "Getümmel" /tmp/spiel.log | grep -av "FEHLER\|ging hier nicht\|Teil [2-6]:\|: steht" | kurz | head -230
echo "-- Blockwesen ohne Block"; grep -a "Tried to load" /tmp/spiel.log | kurz | head -12
echo "-- Fehlerhafte Wesen (mit Bericht)"
python3 - /tmp/spiel.log <<'P'
import collections, re, sys
text = open(sys.argv[1], encoding='utf-8', errors='replace').read()
stuecke = re.split(r'(?=---- Minecraft Crash Report ----)', text)[1:]
gesehen = collections.Counter()
for s in stuecke:
    wer = re.search(r'Entity Type: (\S+)', s)
    art = re.search(r'^Description: (.*)$', s, re.M)
    fehler = re.search(r'^(?:java|net|io|com)\.[\w.$]+(?:Exception|Error)[^\n]*', s, re.M)
    k = (wer.group(1) if wer else '?', art.group(1) if art else '?', fehler.group(0)[:160] if fehler else '?')
    gesehen[k] += 1
    if gesehen[k] == 1 and len(gesehen) <= 40:
        print('==', *k, sep=' | ')
        zeilen = [z.strip() for z in s.splitlines() if z.startswith('\tat ')]
        for z in [z for z in zeilen if 'sirschrolli' in z or 'minecraft' in z][:14]:
            print('    ', z[:200])
print(len(stuecke), 'Berichte,', len(gesehen), 'verschiedene')
P
for f in run/crash-reports/*.txt; do [ -e "$f" ] || continue; echo "-- ABSTURZ $(basename "$f")"; grep -aE "^Description|Exception|^	at |Entity Type|Entity Name" "$f" | cut -c1-220 | head -40; done
echo "-- Übrige Fehler und Warnungen"
grep -aE "ERROR|FATAL|WARN|Exception|Caused by" /tmp/spiel.log | grep -avE "Showcase\] Übersetzung|narrator|OpenAL|libflite|flite|Realms|authlib|oshi|OpenGL" | sed -E 's/^\[[0-9:]+\] //; s/[0-9a-f]{8}-[0-9a-f-]{27}/UUID/g; s/-?[0-9]+(\.[0-9]+)?/N/g' | cut -c1-220 | sort | uniq -c | sort -rn | head -60
for f in run/screenshots/*.png; do [ -e "$f" ] && convert "$f" -resize 960x -quality 80 "/tmp/bilder/$(basename "$f" .png).jpg"; done
echo "GETÜMMEL ENDET"
