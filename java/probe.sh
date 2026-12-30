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
  # (c:Klasse: auch die privaten Methoden und was sie tun)
  for c in $SIGNATUREN; do echo "== $c"; F=""; M=70; case $c in c:*) F="-p -c"; M=2600; c=${c#c:};; l:*) F="-protected"; M=600; c=${c#l:};; esac; javap $F -cp "$CP" "$c" 2>&1 | grep -v "^Compiled" | cut -c1-260 | head -$M; done
fi
# Nur bestimmte Tests (TESTS='kingdomsatwar:realm_troop_*'), auf Wunsch vorher die Datengenerierung (DATEN=1)
if [ "$R" = 0 ] && [ -n "${TESTS:-}" ]; then
  if [ -n "${DATEN:-}" ]; then ./gradlew runData --console=plain > ../daten.log 2>&1; echo "DATEN $?"; fi
  for t in $TESTS; do
    JAVA_TOOL_OPTIONS="${EIGEN:-}" timeout "${SEKUNDEN:-1500}" ./gradlew runGameTestServer -Ptests="$t" --console=plain > ../tests.log 2>&1; echo "TESTS $t: $?"
    grep -aE "LogTestReporter\]: |required tests|All [0-9]+ required|GameTestServer\]:    - |GAME TESTS COMPLETE|MESSUNG " ../tests.log | cut -c1-900 | tail -160
    grep -aE "Exception|Caused by|\bat io\.github\.sirschrolli" ../tests.log | cut -c1-260 | sort | uniq -c | sort -rn | head -20
  done
fi
if [ "$R" = 0 ] && [ -n "${SZENEN:-}" ]; then
  sudo apt-get install -y -q xvfb libgl1-mesa-dri libglx-mesa0 libegl1 mesa-vulkan-drivers imagemagick > ../apt.log 2>&1 || tail -3 ../apt.log
  mkdir -p run
  printf '%s\n' onboardAccessibility:false tutorialStep:none narrator:0 skipMultiplayerWarning:true joinedFirstServer:true "renderDistance:${SICHT:-10}" simulationDistance:6 guiScale:2 \
    maxFps:30 enableVsync:false pauseOnLostFocus:false overrideWidth:1280 overrideHeight:720 soundCategory_master:0.0 lang:de_de > run/options.txt
  # Hängt das Spiel (seit 30.12. gesucht), stehen nach 5,5 und 7 Minuten die Aufrufe der beiden wichtigen Fäden im Protokoll
  ( for W in ${WACHE:-330 420}; do sleep "$W"; for P in $(jps -q); do jstack "$P" 2>/dev/null | grep -aE -A34 '^"(Server thread|Render thread)"' | sed "s/^/WACHE $W: /"; done; done ) & WACHT=$!
  JAVA_TOOL_OPTIONS="-Dkingdomsatwar.showcase=$SZENEN" LIBGL_ALWAYS_SOFTWARE=1 timeout "${SEKUNDEN:-1500}" xvfb-run -a -s "-screen 0 1280x720x24" ./gradlew runClient --console=plain > ../client.log 2>&1
  C=$?; echo "CLIENT $C"; kill "$WACHT" 2>/dev/null
  [ "$C" = 0 ] || tail -25 ../client.log | cut -c1-240 | sed 's/^/ENDE: /'
  grep -aE "\[Showcase\]" ../client.log | grep -av "Saving chunks" | cut -c1-220 | head -80
  grep -aE "Exception|FATAL|Caused by|\bat io\.github\.sirschrolli" ../client.log | cut -c1-260 | head -30
  # Filme: Bildfolgen film_NAME_0000.png … werden hier zum Film (das Protokoll fasst je Lauf nur ein paar Megabyte: kurz halten)
  if ls run/screenshots/film_*_0000.png > /dev/null 2>&1; then
    sudo apt-get install -y -q ffmpeg > ../apt2.log 2>&1 || tail -3 ../apt2.log
    for a in run/screenshots/film_*_0000.png; do
      P=$(basename "$a" _0000.png)
      ffmpeg -loglevel error -y -framerate 20 -i "run/screenshots/${P}_%04d.png" -vf "scale=${BREITE:-960}:-2" -c:v libx264 -preset slow -crf "${GUETE:-26}" -pix_fmt yuv420p "/tmp/$P.mp4"
      echo "FILM $P: $(ls run/screenshots/${P}_*.png | wc -l) Bilder, $(stat -c %s "/tmp/$P.mp4") Byte"
      echo "FILM BEGINNT $P"; base64 -w 900 "/tmp/$P.mp4"; echo "FILM ENDET $P"
      find run/screenshots -name "${P}_*.png" -delete
    done
  fi
  for f in run/screenshots/*.png; do
    [ -e "$f" ] || continue
    B=$(basename "$f" .png); convert "$f" -resize "${BREITE:-960}x" -quality 82 "/tmp/$B.jpg"
    echo "BILD BEGINNT $B"; base64 -w 900 "/tmp/$B.jpg"; echo "BILD ENDET $B"
  done
fi
echo "PROBE ENDET"
