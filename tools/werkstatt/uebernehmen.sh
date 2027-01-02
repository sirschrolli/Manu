#!/usr/bin/env bash
# uebernehmen.sh [-n] ZWEIG… – holt den Stand eines Mitarbeiters (agent/ZWEIG) als EINEN Commit in den Hauptzweig (merge --squash: so kommt auch
# mit, was er beim Einholen des Hauptzweigs angepasst hat) und lädt den Hauptzweig gleich hoch (seit dem Verlust vom 28.12., 1:20).
# Den zuletzt geholten Stand merkt es sich in /home/claude/werk/stand/ZWEIG. -n: nur zeigen.
# Bei einem Streit um Dateien, die im Hauptzweig vollständig sind, gilt dessen Fassung; sonst hält es an (dann von Hand lösen und
# „uebernehmen.sh --fertig ZWEIG“ rufen).
set -uo pipefail
export LC_ALL=C.UTF-8
cd /home/claude/manu || exit 2
STAND=/home/claude/werk/stand; mkdir -p "$STAND"
FUSS="
Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01WtHWA3vocSHZRRDbAFtTSP"
neu() { local Z=$1 A=""; [ -f "$STAND/$Z" ] && A="^$(cat "$STAND/$Z")"; git log --reverse --no-merges --format=%s "agent/$Z" ^phase-1-grundprojekt $A | grep -vxF -f <(git log --format=%s -400 phase-1-grundprojekt); }
fertig() { # ZWEIG – festschreiben und hochladen
  if git grep -lE "^(<<<<<<<|>>>>>>>) " -- bedrock src tools > /tmp/marken.txt 2>/dev/null; then echo "NOCH STREIT in:"; cat /tmp/marken.txt; return 1; fi
  local Z=$1 T L W; T=$(cat "$STAND/.offen_$Z" 2>/dev/null || git rev-parse "agent/$Z"); L=$(neu "$Z" | sed 's/^/- /')
  git add -A bedrock src tools docs 2>/dev/null
  W=Bedrock; git diff --cached --name-only | grep -q "^src/main/java" && W=Mod
  if git diff --cached --quiet; then echo "   (nichts Neues im Inhalt)"; else
    git commit -q -m "$W: Stand von $Z übernommen [skip ci]

$L
(agent/$Z bis ${T:0:8})
$FUSS" && echo "   -> $(git log --oneline -1 | sed -E 's/^(.{80}).*/\1/')"
    timeout 100 git push -q origin phase-1-grundprojekt 2>&1 | grep -v "moved\|remote:" | head -3; fi
  echo "$T" > "$STAND/$Z"
}
if [ "${1:-}" = --fertig ]; then fertig "$2"; exit; fi
NUR=""; [ "${1:-}" = -n ] && { NUR=1; shift; }
for Z in "$@"; do
  T=$(git rev-parse "agent/$Z"); [ -f "$STAND/$Z" ] && [ "$(cat "$STAND/$Z")" = "$T" ] && continue
  git merge-base --is-ancestor "$T" phase-1-grundprojekt && continue
  echo "== $Z"; neu "$Z" | sed 's/^/   /'; [ -n "$NUR" ] && continue
  # Eigene offene Änderungen verhinderten das Holen, und nur sie kämen unter seinem Namen ins Buch (so geschehen am 27.12.)
  if [ -n "$(git status --porcelain --untracked-files=no)" ]; then echo "NICHTS GEHOLT: Hier sind noch eigene Änderungen offen – erst festschreiben"; git status --short | head -5; exit 1; fi
  echo "$T" > "$STAND/.offen_$Z"      # (der Zweig kann weiterwachsen, während ein Streit gelöst wird)
  git merge --squash "$T" > /tmp/uebernehmen.log 2>&1
  for F in bedrock/tools/build.py bedrock/bp/scripts/themes.js; do
    git diff --name-only --diff-filter=U | grep -qx "$F" && git checkout -q --ours -- "$F" && git add "$F" && echo "   ($(basename "$F"): Hauptzweig)"
  done
  # Kennt der Zweig genau die Fassung, die im Hauptzweig steht, dann ist seine neuere eine Fortsetzung davon: Sie gilt
  for F in $(git diff --name-only --diff-filter=U); do
    B=$(git rev-parse "phase-1-grundprojekt:$F" 2>/dev/null) || continue
    for C in $(git log --format=%H -60 "$T" -- "$F"); do
      if [ "$(git rev-parse "$C:$F" 2>/dev/null)" = "$B" ]; then git checkout -q --theirs -- "$F" && git add "$F" && echo "   ($F: fortgesetzt)"; break; fi
    done
  done
  if [ -n "$(git diff --name-only --diff-filter=U)" ]; then echo "KONFLIKT in:"; git diff --name-only --diff-filter=U; exit 1; fi
  fertig "$Z"
done
