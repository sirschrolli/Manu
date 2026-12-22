#!/usr/bin/env bash
# bds.sh BP [RP] [SEKUNDEN] – startet den Bedrock-Server von Mojang mit den Paketen, wartet auf „[KAW] FERTIG“ (mit --proben gebaut: auf
# „[KAW] PROBEN ENDE“) oder die Zeit und zeigt sein Protokoll. Läuft in der Cloud (GitHub Actions): Den Server lädt er dort von Mojangs
# eigener Seite. Der Minecraft-EULA dafür hat sirschrolli am 22. Dezember 2026 zugestimmt.
#   BETA=1   schaltet die Beta-Schnittstellen der Welt ein (für Prüfungen mit simulierten Spielern)
#   SAMEN=7  Weltsamen
set -uo pipefail
HIER=$(cd "$(dirname "$0")" && pwd)
BP=$(realpath "$1"); RP=${2:-}; [ -n "$RP" ] && RP=$(realpath "$RP"); ZEIT=${3:-120}
ARBEIT=${ARBEIT:-/tmp/bds}; mkdir -p "$ARBEIT"; cd "$ARBEIT"
if [ ! -x bedrock_server ]; then
  URL=$(curl -fsSL -A "Mozilla/5.0" https://net-secondary.web.minecraft-services.net/api/v1.0/download/links | python3 -c 'import json,sys; print(next(l["downloadUrl"] for l in json.load(sys.stdin)["result"]["links"] if l["downloadType"]=="serverBedrockLinux"))')
  curl -fsSL -A "Mozilla/5.0" -o server.zip "$URL" && unzip -q -o server.zip && rm server.zip; chmod +x bedrock_server
fi
WELT=probe
lauf() { # lauf SEKUNDEN MUSTER – startet, wartet auf das Muster, beendet
  rm -f ein; mkfifo ein; : > ausgabe.txt
  ( LD_LIBRARY_PATH=. ./bedrock_server < ein > ausgabe.txt 2>&1; echo "ENDE $?" >> ausgabe.txt ) &
  exec 3> ein
  for _ in $(seq 1 "$1"); do grep -q "$2\|^ENDE" ausgabe.txt && break; sleep 1; done
  echo "stop" >&3; for _ in $(seq 1 30); do grep -q "^ENDE" ausgabe.txt && break; sleep 1; done; exec 3>&-
}
cat > server.properties <<EOP
server-name=KaW Probe
gamemode=survival
difficulty=hard
allow-cheats=true
max-players=5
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
rm -rf "worlds/$WELT" development_behavior_packs/kaw development_resource_packs/kaw
if [ -n "${BETA:-}" ]; then
  lauf 60 "Server started"
  python3 "$HIER/leveldat.py" "worlds/$WELT/level.dat" gametest
fi
mkdir -p "worlds/$WELT" development_behavior_packs development_resource_packs
cp -r "$BP" development_behavior_packs/kaw
[ -n "$RP" ] && cp -r "$RP" development_resource_packs/kaw
python3 - "$BP" "$RP" "worlds/$WELT" <<'PY'
import json, sys
bp, rp, w = sys.argv[1:4]
def ein(p, z):
    h = json.load(open(p + '/manifest.json'))['header']
    json.dump([{"pack_id": h['uuid'], "version": h['version']}], open(z, 'w'))
ein(bp, w + '/world_behavior_packs.json')
if rp: ein(rp, w + '/world_resource_packs.json')
PY
MUSTER="\[KAW\] FERTIG"; [ -d "$BP/scripts/tests" ] && MUSTER="\[KAW\] PROBEN ENDE"
lauf "$ZEIT" "$MUSTER"
grep -v "TELEMETRY\|telemetry\|Telemetry\|^NO LOG\|Contents of server.properties\|Profiler config\|handheld/src-server\|To enable this feature\|======\|Session ID\|Build ID\|Commit ID\|Branch:\|##\|CREATING VANILLA\|#  " ausgabe.txt
