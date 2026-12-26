#!/usr/bin/env bash
# bds.sh BP [RP] [SEKUNDEN] – startet den Bedrock-Server von Mojang mit den Paketen, wartet auf „[KAW] FERTIG“ (mit --proben gebaut: auf
# „[KAW] PROBEN ENDE“) oder die Zeit und zeigt sein Protokoll. Läuft in der Cloud (GitHub Actions): Den Server lädt er dort von Mojangs
# eigener Seite. Der Minecraft-EULA dafür hat sirschrolli am 22. Dezember 2026 zugestimmt.
#   BETA=1   Welt mit Beta-Schnittstellen und dem Hilfspaket „spieler“ daneben: Proben können simulierte Spieler herbeiholen (das Addon selbst
#            benutzt weiter nur stabile Schnittstellen)
#   SAMEN=7  Weltsamen
#   AKTE=1.0.0  in den Akten der Welt steht diese Fassung, eingerichtet ist die neue – so ist es nach einem Update
#   Liegt neben BP ein Ordner „vorher“ mit einer früheren Fassung (vorher/bp), lebt erst ein Spieler damit in der Welt (tools/strecke/pionier), dann kommt BP über
#   dieselbe Welt – mit AKTE=1.0.3 ist das genau ein Update (BETA=1). Mit einer Datei vorher/muster (erste Zeile: woran man das Ende erkennt, zweite: wie viele
#   Sekunden höchstens) kommt kein Pionier: Dann bringt vorher/bp selbst mit, was es in der Welt hinterlässt (tools/umzug.sh).
#   LAST=1   schreibt mit, wie viel Rechenzeit die Fäden des Servers brauchen (tools/auslastung.py)
#   SCHWACH=50  der Server bekommt einen einzigen Kern und davon höchstens 50 % – ungefähr wie ein Realm, der sich seine Maschine teilt
#   STRECKE=3   statt Proben: drei simulierte Spieler stehen, rennen und reiten durch neues Land, und gemessen werden die Ticks (tools/strecke/, mit BETA=1).
#               Zum Vergleich ohne Addon: das Paket tools/strecke/nackt. PROFIL=1 schreibt dabei das Skript-Profil jeder Lage mit (tools/profil.py)
#   Liegt neben BP ein Ordner „reihe“ mit mehreren Paketen (reihe/NAME/bp), laufen sie nacheinander auf demselben Rechner: Die von GitHub sind verschieden
#   schnell, nur so lassen sich Fassungen vergleichen.
#   Eine Probe kann prüfen, was einen Absturz übersteht: Schreibt sie „[KAW] ABSTURZ“, stirbt der Server auf der Stelle (kill -9), bei
#   „[KAW] NEUSTART“ hält er ordentlich an – und beide Male startet er mit derselben Welt noch einmal (höchstens viermal).
#   FLACH=1  flache Welt im Kreativmodus; WELT_RAUS=1 schreibt sie danach (ohne Pakete) als base64 ins Protokoll – daraus wird die fertige Welt
#            einer Probefassung (tools/welt.py)
set -uo pipefail
HIER=$(cd "$(dirname "$0")" && pwd)
BP=$(realpath "$1"); RP=${2:-}; [ -n "$RP" ] && RP=$(realpath "$RP"); ZEIT=${3:-120}
REIHE="$(dirname "$BP")/reihe"
if [ -d "$REIHE" ]; then
  grep -m1 "model name" /proc/cpuinfo; nproc; python3 -c 'import time; t = time.time(); x = sum(i * i % 7 for i in range(6_000_000)); print(f"Rechnerprobe {time.time() - t:.2f} s")'
  for paket in "$REIHE"/*/; do
    mkdir -p /tmp/einzeln; rm -rf /tmp/einzeln/*; mv "${paket%/}" /tmp/einzeln/paket; echo "[KAW] FASSUNG $(basename "$paket")"
    RPE=""; [ -d /tmp/einzeln/paket/rp ] && RPE=/tmp/einzeln/paket/rp; bash "$0" /tmp/einzeln/paket/bp "$RPE" "$ZEIT"
  done
  exit 0
fi
ARBEIT=${ARBEIT:-/tmp/bds}; mkdir -p "$ARBEIT"; cd "$ARBEIT"
if [ ! -x bedrock_server ]; then
  URL=$(curl -fsSL -A "Mozilla/5.0" https://net-secondary.web.minecraft-services.net/api/v1.0/download/links | python3 -c 'import json,sys; print(next(l["downloadUrl"] for l in json.load(sys.stdin)["result"]["links"] if l["downloadType"]=="serverBedrockLinux"))')
  curl -fsSL -A "Mozilla/5.0" -o server.zip "$URL" && unzip -q -o server.zip && rm server.zip; chmod +x bedrock_server
fi
WELT=probe
SERVER=(env LD_LIBRARY_PATH=. ./bedrock_server)
# (kurze Takte von zehn Millisekunden: Sonst stünde der Server jedes Mal fünfzig am Stück, und die Ticks holperten nur davon)
gedrosselt() { SERVER=(sudo systemd-run --scope --quiet --collect --uid="$(id -u)" --gid="$(id -g)" -p "CPUQuota=$SCHWACH%" -p CPUQuotaPeriodSec=10ms -p AllowedCPUs=0 "${SERVER[@]}"); }
lauf() { # lauf SEKUNDEN MUSTER – startet, wartet auf das Muster, beendet
  rm -f ein; mkfifo ein; : > ausgabe.txt
  ( "${SERVER[@]}" < ein 2>&1 | python3 -u "$HIER/spur.py" > ausgabe.txt; echo "ENDE ${PIPESTATUS[0]}" >> ausgabe.txt ) &
  exec 3> ein
  local an=0 aus=0 sagt=0 zeile
  for _ in $(seq 1 "$1"); do
    # Eine Probe gibt der Konsole Befehle: „[KAW] KONSOLE locate structure village“ – die Antwort steht danach im Protokoll
    while IFS= read -r zeile; do sagt=$((sagt + 1)); echo "${zeile#*KONSOLE }" >&3; done < <(grep -ao "\[KAW\] KONSOLE .*" ausgabe.txt | tail -n +$((sagt + 1)))
    grep -aq "$2\|^ENDE\|\[KAW\] NEUSTART" ausgabe.txt && break
    if grep -aq "\[KAW\] ABSTURZ" ausgabe.txt; then pkill -9 -x bedrock_server; exec 3>&-; sleep 2; return; fi
    # Eine Probe misst, was die Skripte kosten: zwischen „[KAW] PROFIL AN Name“ und „[KAW] PROFIL AUS“ schreibt der Server mit (tools/profil.py wertet aus)
    if [ "$(grep -ac "\[KAW\] PROFIL AN" ausgabe.txt)" -gt $an ]; then an=$((an + 1)); echo "script profiler start" >&3; fi
    if [ "$(grep -ac "\[KAW\] PROFIL AUS" ausgabe.txt)" -gt $aus ]; then aus=$((aus + 1)); echo "script profiler stop" >&3; fi
    sleep 1
  done
  echo "stop" >&3; for _ in $(seq 1 30); do grep -aq "^ENDE" ausgabe.txt && break; sleep 1; done; exec 3>&-
}
PAKET="$(dirname "$BP")/paket"
if [ -d "$PAKET" ]; then     # das Serverpaket (tools/server_paket.py), so wie es jemand zu Hause über Mojangs Server entpackt – ohne jede weitere Hilfe
  cp -r "$PAKET/." .; lauf "$ZEIT" "PROBENENDE"
  cat ausgabe.txt; echo "---- Protokoll des Servers"; cat ContentLog* 2>/dev/null | head -60; echo "---- Welten"; ls worlds worlds/*/db | head -20; exit 0
fi
cat > server.properties <<EOP
server-name=KaW Probe
gamemode=$([ -n "${FLACH:-}" ] && echo creative || echo survival)
$([ -n "${FLACH:-}" ] && echo level-type=FLAT)
difficulty=hard
allow-cheats=true
max-players=20
online-mode=false
server-port=19132
server-portv6=19133
view-distance=${SICHT:-8}
tick-distance=4
level-name=$WELT
level-seed=${SAMEN:-7}
content-log-file-enabled=true
content-log-console-output-enabled=true
content-log-level=verbose
texturepack-required=false
EOP
rm -rf "worlds/$WELT" development_behavior_packs/* development_resource_packs/kaw
if [ -n "${BETA:-}" ]; then
  lauf 60 "Server started"
  python3 "$HIER/leveldat.py" "worlds/$WELT/level.dat" gametest
fi
mkdir -p "worlds/$WELT" development_behavior_packs development_resource_packs
cp -r "$BP" development_behavior_packs/kaw
[ -n "$RP" ] && cp -r "$RP" development_resource_packs/kaw
[ -n "${BETA:-}" ] && cp -r "$HIER/spieler" development_behavior_packs/spieler
DAZU=()
if [ -n "${STRECKE:-}" ]; then
  for n in $(seq 1 "$STRECKE"); do
    cp -r "$HIER/strecke/auge" "development_behavior_packs/auge$n"; sed -i "s/NUMMER/$n/g" "development_behavior_packs/auge$n/manifest.json" "development_behavior_packs/auge$n/scripts/main.js"
    DAZU+=("development_behavior_packs/auge$n")
  done
  cp -r "$HIER/strecke/messer" development_behavior_packs/messer; sed -i "s/\"SICHTWEITE\"/\"${SICHT:-8}\"/; s/\"SPIELER\"/\"$STRECKE\"/; s/\"PROFILIEREN\"/\"${PROFIL:-0}\"/" development_behavior_packs/messer/scripts/main.js
  DAZU+=(development_behavior_packs/messer)
  if [ -f development_behavior_packs/kaw/scripts/story/start.js ]; then
    cp "$HIER/strecke/zaehler.js" development_behavior_packs/kaw/scripts/; printf '\nimport "./zaehler.js";\n' >> development_behavior_packs/kaw/scripts/main.js
  fi
fi
akten() { python3 - "worlds/$WELT/world_behavior_packs.json" "$@" <<'PY'
import json, os, sys
def pack(p):
    h = json.load(open(p + '/manifest.json'))['header']
    old = os.environ.get("AKTE")          # in den Akten der Welt steht noch eine ältere Fassung (so ist es nach einem Update)
    return {"pack_id": h['uuid'], "version": [int(n) for n in old.split(".")] if old and "spieler" not in p else h['version']}
json.dump([pack(p) for p in sys.argv[2:]], open(sys.argv[1], 'w'))
PY
}
VORHER="$(dirname "$BP")/vorher"
if [ -d "$VORHER/bp" ]; then
  mv development_behavior_packs/kaw kaw.neu; cp -r "$VORHER/bp" development_behavior_packs/kaw
  if [ -f "$VORHER/muster" ]; then       # die frühere Fassung bringt selbst mit, was in der Welt geschieht (tools/umzug.sh)
    { read -r ENDE; read -r DAUER; } < "$VORHER/muster"; PIONIER=(); ZEILEN=200
  else
    ENDE="\[KAW\] PIONIER ENDE"; DAUER=${VORHER_ZEIT:-420}; ZEILEN=40; PIONIER=("$HIER/strecke/pionier"); cp -r "$HIER/strecke/pionier" development_behavior_packs/pionier
  fi
  AKTE='' akten "$VORHER/bp" "$HIER/spieler" "${PIONIER[@]}"
  lauf "$DAUER" "$ENDE"; echo "[KAW] VORHER"; grep -a "KAW\]\|ERROR" ausgabe.txt | tail -n "$ZEILEN"; echo "[KAW] NACHHER"
  rm -rf development_behavior_packs/kaw development_behavior_packs/pionier; mv kaw.neu development_behavior_packs/kaw
fi
akten "$BP" ${BETA:+"$HIER/spieler"} "${DAZU[@]}"
[ -n "$RP" ] && python3 -c 'import json,os,sys; h=json.load(open(sys.argv[1]+"/manifest.json"))["header"]; json.dump([{"pack_id":h["uuid"],"version":[int(n) for n in os.environ["AKTE"].split(".")] if os.environ.get("AKTE") else h["version"]}], open(sys.argv[2],"w"))' "$RP" "worlds/$WELT/world_resource_packs.json"
MUSTER="\[KAW\] FERTIG"; [ -d "$BP/scripts/tests" ] || [ -n "${STRECKE:-}" ] && MUSTER="\[KAW\] PROBEN ENDE"
[ -n "${SCHWACH:-}" ] && gedrosselt
[ -n "${LAST:-}" ] && { python3 "$HIER/auslastung.py" "$ZEIT" > auslastung.txt & }
lauf "$ZEIT" "$MUSTER"; : > alles.txt
for _ in 1 2 3 4; do
  grep -aq "\[KAW\] \(ABSTURZ\|NEUSTART\)" ausgabe.txt || break
  cat ausgabe.txt >> alles.txt; echo "---- noch einmal mit derselben Welt" >> alles.txt; lauf "$ZEIT" "$MUSTER"
done
cat ausgabe.txt >> alles.txt; mv alles.txt ausgabe.txt
grep -av "TELEMETRY\|telemetry\|Telemetry\|^NO LOG\|Contents of server.properties\|Profiler config\|handheld/src-server\|To enable this feature\|======\|Session ID\|Build ID\|Commit ID\|Branch:\|##\|CREATING VANILLA\|#  " ausgabe.txt
[ -n "${LAST:-}" ] && cat auslastung.txt
grep -aq "\[KAW\] PROFIL AN" ausgabe.txt && python3 "$HIER/profil.py" "$ARBEIT" "$(grep -ao "\[KAW\] PROFIL AN .*" ausgabe.txt | cut -c17- | tr '\n' '|')"
# Wie viel Speicher die Skripte halten: Eine Probe lässt es den Server aufschreiben („[KAW] KONSOLE script watchdog exportstats“), hier steht dann, was herauskam
grep -aq "\[KAW\] KONSOLE script watchdog exportstats" ausgabe.txt && python3 "$HIER/speicher.py" "$ARBEIT"
if [ -n "${WELT_RAUS:-}" ]; then
  echo "WELT BEGINNT"; tar -C "worlds/$WELT" -cJf - . | base64 -w 160; echo "WELT ENDET"
fi
