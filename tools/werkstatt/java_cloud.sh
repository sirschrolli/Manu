#!/usr/bin/env bash
# java_cloud.sh NAME [SZENEN] [SIGNATUREN] – übersetzt den Hauptzweig samt den Änderungen im Arbeitsordner (git diff HEAD, auch neue Dateien) in der Cloud, macht auf Wunsch
# Bilder einer Vorführung (Klasse client/dev/…Showcase) und zeigt, was eine Klasse anbietet. Nichts davon wird im Hauptzweig festgeschrieben.
#   Protokoll: bds/NAME.java.log, Bilder: bilder_java/NAME/*.jpg. Dauer: 4 Minuten ohne Bilder, etwa 10 mit.
#   SICHT=10 (Sichtweite), BREITE=960 (der Bilder), SEKUNDEN=1500 (höchstens so lange läuft das Spiel)
#   TESTS='kingdomsatwar:realm_troop_*' (nur diese Spieltests, etwa fünf Minuten; mehrere durch Leerzeichen getrennt), DATEN=1 (vorher die Datengenerierung)
#   FENSTER=1920x1080 (Größe des Spielfensters, sonst 1280x720), BILDRATE=120 (so schnell darf das Spiel zeichnen)
#   PATCH=DATEI (diese Änderung statt der des Arbeitsordners nehmen, etwa für eine Gegenprobe ohne die Verbesserung)
#   EIGEN='-Dkingdomsatwar.kopfprobe=true' (Eigenschaften für den Testserver, etwa die Probe aller Monster mit und ohne Kopf: TESTS='kingdomsatwar:mind_survey')
#   TON=1: Das Spiel spielt in eine Datei; was die Vorführung mit „[TON] NAME von/bis“ meldet, liegt danach als bilder_java/NAME/….opus hier (TONRATE=96)
#   Bildfolgen film_NAME_0000.png (Step.record) werden im Lauf zum Film: bilder_java/NAME/film_….mp4 (je Lauf nur ein paar Sekunden; GUETE=26: kleiner ist schöner und größer)
# Mehrere Läufe zugleich gehen (seit 28.12., 18:15). Viele große Bilder in einem Lauf kürzt GitHub: höchstens etwa zwanzig mit BREITE=1280, sonst lieber 960.
set -uo pipefail
S=/home/claude/werk; NAME=${1:?Name}; SZENEN=${2:-}; SIGNATUREN=${3:-}; M=/home/claude/manu; C=$S/ci-tools; NEU=$(mktemp -d)
exec 9> "$S/locks/bds.lock"; flock 9
git -C "$M" fetch -q origin phase-1-grundprojekt
if [ -n "${PATCH:-}" ]; then cp "$PATCH" "$NEU/aenderung.patch"
else git -C "$M" add -N src gradle.properties build.gradle; git -C "$M" diff --binary origin/phase-1-grundprojekt -- src gradle.properties build.gradle > "$NEU/aenderung.patch"; fi
printf 'NAME=%q\nSIGNATUREN=%q\nSZENEN=%q\nSICHT=%q\nBREITE=%q\nSEKUNDEN=%q\nTESTS=%q\nDATEN=%q\nGUETE=%q\nEIGEN=%q\nTON=%q\nTONRATE=%q\nBEFEHL=%q\nFENSTER=%q\nBILDRATE=%q\n' "$NAME" "$SIGNATUREN" "$SZENEN" "${SICHT:-10}" "${BREITE:-960}" "${SEKUNDEN:-1500}" "${TESTS:-}" "${DATEN:-}" "${GUETE:-26}" "${EIGEN:-}" "${TON:-}" "${TONRATE:-96}" "${BEFEHL:-}" "${FENSTER:-1280x720}" "${BILDRATE:-30}" > "$NEU/auftrag.env"
mv "$NEU/aenderung.patch" "$C/java/aenderung.patch"; mv "$NEU/auftrag.env" "$C/java/auftrag.env"; rmdir "$NEU"
cd "$C" || exit 2
git add java .github/workflows/java.yml && git commit -q --allow-empty -m "Java-Probe $NAME $(date +%H:%M:%S)

Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01WtHWA3vocSHZRRDbAFtTSP"
SHA=$(git rev-parse HEAD); git push -q -f origin HEAD:ci/dev-tools 2>&1 | grep -v "moved\|remote:"; flock -u 9
echo "$NAME: $(wc -l < java/aenderung.patch) Zeilen Änderung, unterwegs seit $(date +%H:%M:%S)"
for _ in $(seq 1 "${GEDULD:-400}"); do
  Z=$(gh api "repos/sirschrolli/Manu/actions/runs?head_sha=$SHA&per_page=10" --jq '.workflow_runs[] | select(.name | startswith("Java-Probe")) | "\(.id) \(.status) \(.conclusion)"' 2>/dev/null | head -1)
  [ "$(echo "$Z" | cut -d' ' -f2)" = completed ] && break; sleep 10
done
JOB=$(gh api "repos/sirschrolli/Manu/actions/runs/${Z%% *}/jobs" --jq '.jobs[0].id'); L=$S/bds/$NAME.java.log
for _ in 1 2 3 4 5 6; do gh api "repos/sirschrolli/Manu/actions/jobs/$JOB/logs" 2>/dev/null | LC_ALL=C sed -E 's/^\xEF\xBB\xBF//; s/^[0-9-]+T[0-9:.]+Z ?//' > "$L"; [ -s "$L" ] && break; sleep 6; done
python3 -I - "$L" "$S/bilder_java/$NAME" <<'P'
import base64, re, sys
from pathlib import Path
log, out = Path(sys.argv[1]), Path(sys.argv[2])
text = log.read_text(encoding="utf-8", errors="replace").replace("\r", "")
for name, data in re.findall(r"^BILD BEGINNT (\S+)\n(.*?)^BILD ENDET", text, re.S | re.M):
    out.mkdir(parents=True, exist_ok=True)
    try:
        (out / f"{name}.jpg").write_bytes(base64.b64decode(re.sub(r"(?m)^[0-9.]*Z |\s", "", data)))
    except ValueError as error:                       # (im Protokoll fehlt ein Stück: dieses Bild noch einmal holen)
        print("unvollständig:", name, error)
for name, data in re.findall(r"^FILM BEGINNT (\S+)\n(.*?)^FILM ENDET", text, re.S | re.M):
    out.mkdir(parents=True, exist_ok=True)
    try:
        (out / f"{name}.mp4").write_bytes(base64.b64decode(re.sub(r"(?m)^[0-9.]*Z |\s", "", data)))
        print("Film:", name)
    except ValueError as error:
        print("unvollständig:", name, error)
for name, data in re.findall(r"^TON BEGINNT (\S+)\n(.*?)^TON ENDET", text, re.S | re.M):
    out.mkdir(parents=True, exist_ok=True)
    try:
        (out / f"{name}.opus").write_bytes(base64.b64decode(re.sub(r"(?m)^[0-9.]*Z |\s", "", data)))
        print("Ton:", name)
    except ValueError as error:
        print("unvollständig:", name, error)
print("Bilder:", ", ".join(sorted(p.name for p in out.glob("*.jpg"))) if out.exists() else "keine")
P
echo "fertig: $Z"; sed -n '/^PROBE BEGINNT/,/^PROBE ENDET/p' "$L" | grep -av "^[A-Za-z0-9+/=]\{300,\}$\|\] Screenshot\|^BILD " | head -"${ZEILEN:-60}"
