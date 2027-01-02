#!/usr/bin/env bash
# java_holen.sh LAUF – holt die fertige JAR eines Laufs von build.yml hierher, damit sie im Chat verschickt werden kann (Regel des Nutzers vom 28.12.2026: jede Datei direkt in den Chat).
# Der Speicher, in dem GitHub Artefakte ablegt, ist von hier aus gesperrt. Darum legt ein kleiner Lauf (ci-tools: .github/workflows/datei.yml, Kopie neben dieser Datei) die JAR in Stücken auf
# ci/probe-output; hier wird sie zusammengesetzt, geprüft und der Zweig gleich wieder geleert. Der Nutzer hat diesen Weg am 28.12.2026 ausdrücklich erlaubt – für die JAR, für nichts anderes.
#   Ergebnis: /home/claude/werk/ausgabe/java-VERSION/kingdomsatwar-VERSION.jar, danach mit SendUserFile schicken.
set -euo pipefail
HIER=$(dirname "$(readlink -f "$0")"); LAUF=${1:?Nummer des Laufs}; S=/home/claude/werk; R=sirschrolli/Manu; C=$S/ci-tools
read -r ID NAME DIGEST < <(gh api "repos/$R/actions/runs/$LAUF/artifacts" --jq '.artifacts[] | select(.name | endswith(".jar")) | "\(.id) \(.name) \(.digest)"' | head -1)
SUMME=${DIGEST#sha256:}; [ ${#SUMME} = 64 ] || { echo "keine Prüfsumme: $DIGEST"; exit 1; }
exec 9> "$S/locks/bds.lock"; flock 9
cd "$C"; mkdir -p ci; cp "$HIER/datei.yml" .github/workflows/datei.yml
printf 'artefakt=%s\nname=%s\nsha256=%s\nzeit=%s\n' "$ID" "$NAME" "$SUMME" "$(date +%s)" > "$S/neu/datei.txt"; cp "$S/neu/datei.txt" ci/datei.txt
git add .github/workflows/datei.yml ci/datei.txt; git commit -q -m "Datei holen: $NAME (vom Nutzer erlaubt)

Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01WtHWA3vocSHZRRDbAFtTSP"
SHA=$(git rev-parse HEAD); git push -q -f origin HEAD:ci/dev-tools 2>&1 | grep -v "moved\|remote:" || true
# (gleich wieder heraus: Sonst nähme jede Probe danach den Ablauf mit, bräche diesen Lauf ab und legte die Datei noch einmal öffentlich ab – so geschehen am 28.12.)
git rm -q -f .github/workflows/datei.yml ci/datei.txt; git commit -q -m "Ablauf zum Dateiholen wieder entfernt

Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01WtHWA3vocSHZRRDbAFtTSP"; flock -u 9
Z=""; for _ in $(seq 1 120); do Z=$(gh api "repos/$R/actions/runs?head_sha=$SHA&per_page=10" --jq '.workflow_runs[] | select(.name | startswith("Datei holen")) | "\(.status) \(.conclusion)"'); case "$Z" in completed*) break;; esac; sleep 5; done
[ "$Z" = "completed success" ] || { echo "Der Lauf ist gescheitert: $Z"; exit 1; }
H=$(mktemp -d "$S/neu/holen.XXXXXX"); cd "$H"; git init -q .; git fetch -q --depth 1 "https://github.com/$R" ci/probe-output
V=${NAME#kingdomsatwar-}; O=$S/ausgabe/java-${V%.jar}; mkdir -p "$O"
# (die Stücke gehen gleich aus dem Paket in die Datei: Lägen sie noch einmal einzeln da, brauchte es 850 MB Platz statt 550)
git ls-tree --name-only FETCH_HEAD | grep -F "$NAME.teil_" | sort | while read -r TEIL; do git cat-file blob "FETCH_HEAD:$TEIL"; done > "$O/$NAME"
echo "$SUMME  $O/$NAME" | sha256sum -c
T=$(printf 'Hilfszweig für Prüfläufe, gerade leer.\n' | git hash-object -w --stdin); B=$(printf '100644 blob %s\tLIESMICH.txt\n' "$T" | git mktree)
git push -q -f "https://github.com/$R" "$(git -c user.name=claude -c user.email=noreply@anthropic.com commit-tree "$B" -m geleert):refs/heads/ci/probe-output" 2>&1 | grep -v "moved\|remote:\|negotiation\|acknowledgments" || true
echo "Hilfszweig: $(gh api "repos/$R/git/trees/ci%2Fprobe-output" --jq '[.tree[].path] | join(", ")')"; ls -la "$O"
echo "Zwischenstücke (rund 380 MB) danach von Hand wegwerfen: rm -r $H"
