#!/usr/bin/env bash
# Netzprobe (läuft in der Cloud, im Ordner der Mod): zwei Spiele auf einem Rechner. Der Gastgeber öffnet seine Welt im Heimnetz (client/dev/HostShowcase), der Gast tritt bei und lässt sich
# jeden Gegenstand, jedes Wesen und die Fenster über die Leitung schicken (client/dev/MultiplayerCheck). So fällt auf, was sich nicht verpacken oder auspacken lässt – im Einzelspieler
# sieht man das nie, auf einem Server fliegt man deswegen hinaus. Kein eigener Server, also auch keine Zustimmung zu dessen Bedingungen. Aufruf von hier:
#   DATEN=1 BEFEHL='TEILE=items,entities,windows bash tools/werkstatt/umzug/netz.sh' tools/werkstatt/java_cloud.sh NAME "" ""
set -uo pipefail
mkdir -p /tmp/bilder run
sudo apt-get install -y -q xvfb libgl1-mesa-dri libglx-mesa0 libegl1 mesa-vulkan-drivers imagemagick > /tmp/apt.log 2>&1 || tail -3 /tmp/apt.log
rm -rf ../gast; cp -r . ../gast; mkdir -p ../gast/run
for d in run ../gast/run; do printf '%s\n' onboardAccessibility:false tutorialStep:none narrator:0 skipMultiplayerWarning:true joinedFirstServer:true renderDistance:5 simulationDistance:5 guiScale:2 \
  maxFps:20 enableVsync:false pauseOnLostFocus:false overrideWidth:960 overrideHeight:540 soundCategory_master:0.0 lang:de_de > "$d/options.txt"; done
JAVA_TOOL_OPTIONS="-Dkingdomsatwar.showcase=gastgeber" LIBGL_ALWAYS_SOFTWARE=1 timeout 3300 xvfb-run -a -s "-screen 0 960x540x24" ./gradlew runClient --console=plain > /tmp/wirt.log 2>&1 &
WIRT=$!
for _ in $(seq 1 120); do grep -aq "Netz: offen" /tmp/wirt.log && break; sleep 5; done
Y=$(grep -aoE "Netz: offen .*Boden -?[0-9]+" /tmp/wirt.log | grep -oE -- "-?[0-9]+$" | head -1); echo "WIRT offen, Boden ${Y:-unbekannt}"
if [ -n "${Y:-}" ]; then
  ( cd ../gast && JAVA_TOOL_OPTIONS="-Dkingdomsatwar.mpcheck=${TEILE:-items,entities,windows} -Dkingdomsatwar.mpboden=$Y" LIBGL_ALWAYS_SOFTWARE=1 timeout 2700 xvfb-run -a -s "-screen 0 960x540x24" \
    ./gradlew runClient -Pspieler=Gast -Pbeitreten=127.0.0.1:25599 --console=plain > /tmp/gast.log 2>&1; echo "GAST $?" )
fi
for _ in $(seq 1 24); do kill -0 "$WIRT" 2>/dev/null || break; sleep 5; done
for P in $(jps -l | grep -vi "gradle\|jps" | awk '{print $1}'); do kill -9 "$P"; done
grep -a "Netz:\|Fertig, beende" /tmp/wirt.log | sed -E 's/^\[([0-9:]+)\] \[[^]]*\] \[[^]]*\]: /\1 /' | cut -c1-200
grep -a "\[MP\]" /tmp/gast.log | grep -av "offen:" | sed -E 's/^\[([0-9:]+)\] \[[^]]*\] \[[^]]*\]: /\1 /' | cut -c1-240 | head -120
for l in gast wirt; do
  echo "-- Fehler und Warnungen: $l"
  grep -aE "ERROR|FATAL|WARN|Exception|Caused by|DecoderException|EncoderException|lost connection|Disconnect" "/tmp/$l.log" | grep -avE "Showcase\] Übersetzung|narrator|OpenAL|flite|Realms|authlib|oshi|OpenGL|Ambiguity|\[MP\]" \
    | sed -E 's/^\[[0-9:]+\] //; s/[0-9a-f]{8}-[0-9a-f-]{27}/UUID/g; s/-?[0-9]+(\.[0-9]+)?/N/g' | cut -c1-240 | sort | uniq -c | sort -rn | head -40
done
for f in run/crash-reports/*.txt ../gast/run/crash-reports/*.txt; do [ -e "$f" ] || continue; echo "-- ABSTURZ $f"; grep -aE "^Description|Exception|^	at |Entity Type" "$f" | cut -c1-220 | head -30; done
for f in ../gast/run/screenshots/*.png; do case "$f" in *mp_wesen_*) continue;; esac; [ -e "$f" ] && convert "$f" -resize 640x -quality 78 "/tmp/bilder/$(basename "$f" .png).jpg"; done
echo "NETZ ENDET"
