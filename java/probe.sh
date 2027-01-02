#!/usr/bin/env bash
# Läuft im Ordner der Mod (siehe .github/workflows/java.yml). NAME, SIGNATUREN (Klassen), SZENEN (Vorführungen), BREITE der Bilder: java/auftrag.env
set -uo pipefail
source ../auftrag/java/auftrag.env
echo "PROBE BEGINNT $NAME"
FENSTER=${FENSTER:-1280x720}
./gradlew compileJava --console=plain > ../uebersetzen.log 2>&1; R=$?
echo "ÜBERSETZEN $R"
grep -aE "\.java:[0-9]+: (error|Fehler)|^[0-9]+ error|BUILD |went wrong" -A4 ../uebersetzen.log | cut -c1-260 | head -120
if [ -n "${SIGNATUREN:-}" ]; then
  CP=$(find build/moddev ~/.gradle/caches -name "*.jar" -size +1M 2>/dev/null | grep -E "moddev/artifacts|minecraft|neoforge" | paste -sd:)
  # (c:Klasse: auch die privaten Methoden und was sie tun)
  for c in $SIGNATUREN; do echo "== $c"; F=""; M=70
    # p:Klasse: auch was privat ist (nur die Namen); m:Klasse#methode: was diese eine Methode aufruft und liest; s:MUSTER: wie Klassen heißen
    case $c in
      p:*) javap -p -cp "$CP" "${c#p:}" 2>&1 | grep -v "^Compiled" | sed -E 's/net\.minecraft\.|com\.mojang\.blaze3d\.|java\.(util|lang)\.//g' | cut -c1-260 | head -120; continue;;
      m:*) K=${c#m:}; javap -p -c -cp "$CP" "${K%%#*}" 2>&1 | awk -v n="${K##*#}" '/^  [a-z].*\(.*\)/{p = index($0, n "(") > 0; if (p) print} p && /^ +[0-9]+: /' \
             | sed -E 's/^ +([0-9]+): ([a-z_0-9]+) *(#[0-9]+(, +[0-9]+)?)? */\1 \2 /; s/net\/minecraft\/|com\/mojang\/blaze3d\/|java\/(util|lang)\///g; s/ +\/\/ +/ /' | cut -c1-200 | head -"${ZEILEN_M:-420}"; continue;;
      s:*) echo "$CP" | tr ':' '\n' | while read -r j; do unzip -Z1 "$j" 2>/dev/null; done | grep -E "${c#s:}" | sort -u | head -60; continue;;
    esac
    case $c in c:*) F="-p -c"; M=2600; c=${c#c:};; l:*) F="-protected"; M=600; c=${c#l:};; esac; javap $F -cp "$CP" "$c" 2>&1 | grep -v "^Compiled" | cut -c1-260 | head -$M; done
fi
# Auf Wunsch zuerst die Datengenerierung (DATEN=1), dann nur bestimmte Tests (TESTS='kingdomsatwar:realm_troop_*')
if [ "$R" = 0 ] && [ -n "${DATEN:-}" ]; then
  ./gradlew runData --console=plain > ../daten.log 2>&1; echo "DATEN $?"
  grep -aE "Exception|Caused by|ERROR\]" ../daten.log | cut -c1-260 | sort | uniq -c | sort -rn | head -12
fi
if [ "$R" = 0 ] && [ -n "${TESTS:-}" ]; then
  for t in $TESTS; do
    JAVA_TOOL_OPTIONS="${EIGEN:-}" timeout "${SEKUNDEN:-1500}" ./gradlew runGameTestServer -Ptests="$t" --console=plain > ../tests.log 2>&1; echo "TESTS $t: $?"
    grep -aE "LogTestReporter\]: |required tests|All [0-9]+ required|GameTestServer\]:    - |GAME TESTS COMPLETE|MESSUNG " ../tests.log | cut -c1-900 | tail -160
    grep -aE "Exception|Caused by|\bat .*sirschrolli" ../tests.log | cut -c1-260 | sort | uniq -c | sort -rn | head -20
  done
fi
if [ "$R" = 0 ] && [ -n "${SZENEN:-}" ]; then
  sudo apt-get install -y -q xvfb libgl1-mesa-dri libglx-mesa0 libegl1 mesa-vulkan-drivers imagemagick > ../apt.log 2>&1 || tail -3 ../apt.log
  mkdir -p run
  printf '%s\n' onboardAccessibility:false tutorialStep:none narrator:0 skipMultiplayerWarning:true joinedFirstServer:true "renderDistance:${SICHT:-10}" simulationDistance:6 guiScale:2 \
    maxFps:${BILDRATE:-30} enableVsync:false pauseOnLostFocus:false "overrideWidth:${FENSTER%x*}" "overrideHeight:${FENSTER#*x}" soundCategory_master:$([ -n "${TON:-}" ] && echo 1.0 || echo 0.0) lang:de_de > run/options.txt
  # TON=1: Das Spiel spielt in eine Datei (beidohrig, mit Kopfmodell); die Vorführung meldet „[TON] NAME von SEKUNDE“ und „[TON] NAME bis SEKUNDE“, daraus werden Ausschnitte
  if [ -n "${TON:-}" ]; then
    printf '%s\n' soundCategory_music:0.0 directionalAudio:true >> run/options.txt
    printf '%s\n' '[general]' 'drivers = wave' 'channels = stereo' 'stereo-mode = headphones' 'frequency = 44100' 'sample-type = int16' '[wave]' 'file = /tmp/spielton.wav' > /tmp/alsoft.conf
    export ALSOFT_CONF=/tmp/alsoft.conf ALSOFT_DRIVERS=wave
  fi
  # Hängt das Spiel (seit 30.12. gesucht), stehen nach 5,5 und 7 Minuten die Aufrufe der beiden wichtigen Fäden im Protokoll
  ( for W in ${WACHE:-330 420}; do sleep "$W"; for P in $(jps -q); do jstack "$P" 2>/dev/null | grep -aE -A34 '^"(Server thread|Render thread)"' | sed "s/^/WACHE $W: /"; done; done ) & WACHT=$!
  # Beendet sich das Spiel nach der Vorführung nicht von selbst, steht nach 40 Sekunden im Protokoll, woran es hängt, und es wird abgebrochen (die Filme sind da schon fertig)
  ( while sleep 3; do
      grep -aq "Fertig, beende das Spiel" ../client.log 2>/dev/null || continue
      sleep 40
      for P in $(jps -l | grep -vi "gradle\|jps" | awk '{print $1}'); do
        jstack "$P" 2>/dev/null | grep -aE -A28 '^"(Server thread|Render thread)"' | cut -c1-200 | sed "s/^/HAENGT: /"; kill -9 "$P"
      done
      break
    done ) & ENDET=$!
  JAVA_TOOL_OPTIONS="-Dkingdomsatwar.showcase=$SZENEN" LIBGL_ALWAYS_SOFTWARE=1 timeout "${SEKUNDEN:-1500}" xvfb-run -a -s "-screen 0 ${FENSTER}x24" ./gradlew runClient --console=plain > ../client.log 2>&1
  C=$?; echo "CLIENT $C"; kill "$WACHT" "$ENDET" 2>/dev/null
  [ "$C" = 0 ] || tail -25 ../client.log | cut -c1-240 | sed 's/^/ENDE: /'
  grep -aE "\[Showcase\]" ../client.log | grep -av "Saving chunks" | cut -c1-220 | head -80
  grep -aoE "GELENK .*" ../client.log | cut -c1-1800 | head -4000
  grep -aE "Exception|FATAL|Caused by|\bat .*sirschrolli|^\s+at .*(renderer|LocalPlayer|ClientLevel)" ../client.log | cut -c1-260 | head -30
  if [ -n "${TON:-}" ]; then
    ls -la /tmp/spielton.wav; grep -aE "\[TON\]|\[Klang\]|\[KLANG\]|OpenAL|Raumklang" ../client.log | cut -c1-520 | head -400
    # was wann wo klang und wohin der Spieler sah (für die Hörproben)
    grep -aoE "\[SPUR\] .*" ../client.log | cut -c1-110 | head -9000
    command -v ffmpeg > /dev/null || sudo apt-get install -y -q ffmpeg > ../apt2.log 2>&1 || tail -3 ../apt2.log
    grep -aoE "\[TON\] [a-z0-9_]+ von [0-9.]+" ../client.log | awk '{print $2, $4}' | while read -r T A; do
      B=$(grep -aoE "\[TON\] $T bis [0-9.]+" ../client.log | head -1 | awk '{print $4}'); [ -n "$B" ] || continue
      ffmpeg -loglevel error -y -nostdin -ss "$A" -to "$B" -i /tmp/spielton.wav -c:a libopus -b:a "${TONRATE:-96}k" "/tmp/$T.opus" || continue
      echo "TON BEGINNT $T"; base64 -w 900 "/tmp/$T.opus"; echo "TON ENDET $T"
    done
  fi
  # Filme: Bildfolgen film_NAME_0000.png … werden hier zum Film (das Protokoll fasst je Lauf nur ein paar Megabyte: kurz halten)
  if ls run/screenshots/film_*_0000.png > /dev/null 2>&1; then
    sudo apt-get install -y -q ffmpeg > ../apt2.log 2>&1 || tail -3 ../apt2.log
    for a in run/screenshots/film_*_0000.png; do
      P=$(basename "$a" _0000.png)
      ffmpeg -loglevel error -y -framerate 20 -i "run/screenshots/${P}_%04d.png" -vf "scale=${BREITE:-960}:-2" -c:v libx264 -preset "${TEMPO:-slow}" -crf "${GUETE:-26}" -pix_fmt yuv420p "/tmp/$P.mp4"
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
# eigener Diagnosebefehl (BEFEHL='…'), läuft zuletzt im Ordner der Mod
if [ -n "${BEFEHL:-}" ]; then
  echo "BEFEHL BEGINNT"; bash -c "$BEFEHL" > /tmp/befehl.log 2>&1; cut -c1-300 /tmp/befehl.log | head -900; echo "BEFEHL ENDET"
  # Bilder, die der Befehl nach /tmp/bilder gelegt hat
  for f in /tmp/bilder/*.jpg; do
    [ -e "$f" ] || continue
    B=$(basename "$f" .jpg); echo "BILD BEGINNT $B"; base64 -w 900 "$f"; echo "BILD ENDET $B"
  done
fi
echo "PROBE ENDET"
