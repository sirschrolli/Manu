#!/usr/bin/env bash
# Läuft im Ordner der Mod (siehe .github/workflows/java.yml). NAME, SIGNATUREN (Klassen), SZENEN (Vorführungen), BREITE der Bilder: java/auftrag.env
set -uo pipefail
source ../auftrag/java/auftrag.env
echo "PROBE BEGINNT $NAME"
./gradlew compileJava --console=plain > ../uebersetzen.log 2>&1; R=$?
echo "ÜBERSETZEN $R"
grep -aE "\.java:[0-9]+: (error|Fehler)|^[0-9]+ error|BUILD |went wrong" -A4 ../uebersetzen.log | cut -c1-260 | head -120
if [ -n "${SIGNATUREN:-}" ]; then
  CP=$(find build/moddev ~/.gradle/caches -name "*.jar" -size +1M 2>/dev/null | grep -E "moddev/artifacts|minecraft|neoforge" | paste -sd:)
  for c in $SIGNATUREN; do echo "== $c"; javap -cp "$CP" "$c" 2>&1 | grep -v "^Compiled" | cut -c1-260 | head -70; done
fi
if [ "$R" = 0 ] && [ -n "${SZENEN:-}" ]; then
  sudo apt-get install -y -q xvfb libgl1-mesa-dri libglx-mesa0 libegl1 mesa-vulkan-drivers imagemagick > ../apt.log 2>&1 || tail -3 ../apt.log
  mkdir -p run
  printf '%s\n' onboardAccessibility:false tutorialStep:none narrator:0 skipMultiplayerWarning:true joinedFirstServer:true "renderDistance:${SICHT:-10}" simulationDistance:6 guiScale:2 \
    maxFps:30 enableVsync:false pauseOnLostFocus:false overrideWidth:1280 overrideHeight:720 soundCategory_master:0.0 lang:de_de > run/options.txt
  JAVA_TOOL_OPTIONS="-Dkingdomsatwar.showcase=$SZENEN" LIBGL_ALWAYS_SOFTWARE=1 timeout "${SEKUNDEN:-1500}" xvfb-run -a -s "-screen 0 1280x720x24" ./gradlew runClient --console=plain > ../client.log 2>&1
  echo "CLIENT $?"
  grep -aE "\[Showcase\]|Backend|renderer|Renderer:" ../client.log | cut -c1-220 | head -60
  grep -aE "Exception|FATAL|Caused by|\bat io\.github\.sirschrolli" ../client.log | cut -c1-260 | head -30
  for f in run/screenshots/*.png; do
    [ -e "$f" ] || continue
    B=$(basename "$f" .png); convert "$f" -resize "${BREITE:-960}x" -quality 82 "/tmp/$B.jpg"
    echo "BILD BEGINNT $B"; base64 -w 900 "/tmp/$B.jpg"; echo "BILD ENDET $B"
  done
fi
echo "PROBE ENDET"
