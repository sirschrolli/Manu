#!/usr/bin/env bash
# bds_cloud.sh NAME ORDNER [SEKUNDEN] – prüft ORDNER/bp und ORDNER/rp auf dem echten Bedrock-Server in der Cloud und zeigt sein Protokoll
# (dauert etwa eine Minute). NAME unterscheidet gleichzeitige Prüfungen. Bilder und Klänge bleiben hier (der Server braucht sie nicht).
#   BETA=1 SAMEN=7 SICHT=8 werden weitergereicht. Die Kacheln der Bauwerke gehen mit (gepackt nur 2,5 MB); BAUWERKE=0 lässt sie hier.
#   SCHWACH=50 (ein Kern, davon 50 %) und STRECKE=3 (Messstrecke mit drei Spielern, BETA=1) ebenso, siehe bedrock/tools/bds.sh; meist mit LAST=1 oder PROFIL=1.
#   ORDNER/reihe/NAME/bp: mehrere Fassungen nacheinander auf demselben Rechner; dauert es länger als 28 Minuten: GEDULD=900 (mal fünf Sekunden warten; sonst 600 = 50 Minuten).
#   Protokoll: $S/bds/NAME.log
# Diese Datei nie an Ort und Stelle ändern, sondern neu schreiben und mit mv austauschen: Bash liest laufende Scripts Stück für Stück nach.
# (28.12., 1:25: nach dem Tausch des Rechners aus dem Verlauf von b13-schloss wieder hingeschrieben; neu ist nur, dass sich ci-tools selbst anlegt.)
set -uo pipefail
S=/home/claude/werk; NAME=${1:?Name}; DIR=$(realpath "${2:?Ordner}"); ZEIT=${3:-120}
ZWEIG=ci/dev-tools; REPO=$S/ci-tools; mkdir -p "$S/bds" "$S/locks"
PACK=$(mktemp -d); mkdir -p "$PACK/p"
if [ "${BAUWERKE:-1}" != 0 ]; then cp -rl "$DIR/bp" "$PACK/p/bp"; else ( cd "$DIR" && tar -cf - --exclude='bp/structures' bp ) | tar -xf - -C "$PACK/p"; fi
if [ -d "$DIR/rp" ]; then ( cd "$DIR" && tar -cf - --exclude='*.png' --exclude='*.ogg' --exclude='*.tga' --exclude='*.fsb' rp ) | tar -xf - -C "$PACK/p"; fi
if [ -d "$DIR/paket" ]; then ( cd "$DIR" && tar -cf - --exclude='*.png' --exclude='*.ogg' --exclude='*.tga' --exclude='*.fsb' paket ) | tar -xf - -C "$PACK/p"; fi      # das Serverpaket
[ -d "$DIR/reihe" ] && cp -rl "$DIR/reihe" "$PACK/p/reihe" && find "$PACK/p/reihe" \( -name '*.png' -o -name '*.ogg' -o -name '*.tga' -o -name '*.fsb' \) -delete      # mehrere Fassungen nacheinander auf demselben Rechner (bds.sh)
[ -d "$DIR/vorher" ] && cp -rl "$DIR/vorher" "$PACK/p/vorher" && find "$PACK/p/vorher" \( -name '*.png' -o -name '*.ogg' -o -name '*.tga' -o -name '*.fsb' \) -delete      # eine frühere Fassung, die zuerst in der Welt spielt
printf 'export ZEIT=%q BETA=%q SAMEN=%q SICHT=%q FLACH=%q WELT_RAUS=%q AKTE=%q LAST=%q SCHWACH=%q STRECKE=%q PROFIL=%q\n' "$ZEIT" "${BETA:-}" "${SAMEN:-7}" "${SICHT:-8}" "${FLACH:-}" "${WELT_RAUS:-}" "${AKTE:-}" "${LAST:-}" "${SCHWACH:-}" "${STRECKE:-}" "${PROFIL:-}" > "$PACK/p/umgebung"
# (gepackt wird vor der Sperre: Sie hält nur noch das Festschreiben und Hochladen, damit sich die Läufe aller Helfer nicht stauen)
tar -C "$PACK/p" -cf - . | nice -n 5 xz -0 -T2 > "$PACK/$NAME.tar.xz"; rm -rf "${PACK:?}/p"
exec 9> "$S/locks/bds.lock"; flock 9
# Fehlt der Arbeitsbaum, entsteht er hier: der Zweig, wie er bei GitHub liegt, und darauf EIN eigener Commit, den jeder Lauf ersetzt (--amend). Was vorher auf dem Zweig lag, bleibt darunter
# erhalten – auch das Paket des letzten Laufs von vor dem Tausch.
if [ ! -e "$REPO/.git" ]; then
  git -C /home/claude/manu worktree prune
  git -C /home/claude/manu fetch -q --depth 5 origin "$ZWEIG" && git -C /home/claude/manu worktree add -q --detach "$REPO" FETCH_HEAD \
    && git -C "$REPO" commit -q --allow-empty -m "Bedrock-Probe: neuer Anfang $(date +%H:%M:%S)" || { echo "ci-tools ließ sich nicht anlegen" >&2; exit 2; }
fi
cd "$REPO" || exit 2
mkdir -p bedrock/lauf; rm -f bedrock/lauf/*.tar.xz
mv "$PACK/$NAME.tar.xz" "bedrock/lauf/$NAME.tar.xz"; echo "$NAME" > bedrock/lauf/JETZT
rm -rf "${PACK:?}"
git add bedrock .github/workflows/bedrock.yml && git commit -q --amend -m "Bedrock-Probe $NAME $(date +%H:%M:%S)

Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01WtHWA3vocSHZRRDbAFtTSP" || git commit -q -m "Bedrock-Probe $NAME"
SHA=$(git rev-parse HEAD)
git push -q -f origin HEAD:$ZWEIG 2>&1 | grep -v "moved\|remote:" ; flock -u 9
# Alle Wartenden teilen sich EINE Anfrage alle zwölf Sekunden (jeder für sich alle fünf: zusammen ein ganzer Rechenkern und mehr Anfragen, als GitHub erlaubt)
STATUS=$S/bds/laeufe.txt
blick() {
  local jetzt alt; printf -v jetzt '%(%s)T' -1; alt=$(stat -c %Y "$STATUS" 2>/dev/null || echo 0)
  [ $((jetzt - alt)) -lt 12 ] && return
  ( flock -n 8 || exit 0
    gh api "repos/sirschrolli/Manu/actions/runs?branch=ci/dev-tools&per_page=100" --jq '.workflow_runs[] | select(.name=="Bedrock") | "\(.head_sha) \(.id) \(.status)"' > "$STATUS.neu" 2>/dev/null
    if [ -s "$STATUS.neu" ]; then mv "$STATUS.neu" "$STATUS"; else touch "$STATUS"; fi
  ) 8> "$S/locks/blick.lock"
}
# (die gemeinsame Liste kennt nur die letzten hundert Läufe: Fehlt der eigene darin, einmal je Minute selbst nachfragen)
frage() { gh api "repos/sirschrolli/Manu/actions/runs?head_sha=$SHA&per_page=5" --jq '.workflow_runs[] | select(.name=="Bedrock") | "\(.id) \(.status)"' 2>/dev/null | head -1; }
LAUF=""; FEHLT=0
for i in $(seq 1 "${GEDULD:-600}"); do
  blick; ZEILE=$(grep -m1 "^$SHA " "$STATUS" 2>/dev/null); LAUF=${ZEILE#* }
  if [ -n "$ZEILE" ]; then FEHLT=0; else FEHLT=$((FEHLT + 1)); [ $((FEHLT % 12)) = 0 ] && LAUF=$(frage); fi
  [ "${LAUF#* }" = completed ] && break; sleep 5
done
if [ "${LAUF#* }" != completed ]; then      # steht er nicht (mehr) in der gemeinsamen Liste: einmal selbst fragen
  LAUF=$(frage)
fi
JOB=$(gh api "repos/sirschrolli/Manu/actions/runs/${LAUF% *}/jobs" --jq '.jobs[0].id')
# (gleich nach dem Ende ist das Protokoll manchmal noch leer: dann noch einmal holen)
for i in 1 2 3 4 5 6 7 8; do
  gh api "repos/sirschrolli/Manu/actions/jobs/$JOB/logs" 2>/dev/null | cut -c30- | sed -n '/PROBE BEGINNT/,/PROBE ENDET/p' | grep -av "^##\[" > "$S/bds/$NAME.log"
  [ -s "$S/bds/$NAME.log" ] && break; sleep 6
done
# (steht ein anderer Name darin, gehört das Protokoll zu einem fremden Lauf: dann lieber keins)
if ! grep -aqx "PROBE BEGINNT $NAME" "$S/bds/$NAME.log"; then : > "$S/bds/$NAME.log"; echo "KEIN PROTOKOLL für $NAME (Lauf ${LAUF:-unbekannt}, Stand $SHA)" >&2; exit 1; fi
cat "$S/bds/$NAME.log"
