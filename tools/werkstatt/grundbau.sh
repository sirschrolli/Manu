#!/usr/bin/env bash
# grundbau.sh [STAND] – baut das Grundpaket aus einem eigenen Arbeitsbaum (agenten/grundbau), damit der Hauptzweig nebenher weiterwachsen darf.
S=/home/claude/werk; W=$S/agenten/grundbau
exec 7> $S/locks/vollbau.lock; flock 7
[ -n "${1:-}" ] && git -C $W checkout -q --detach "$1"
export KAW_JAVA=/home/claude/manu KAW_CACHE=$S/bau/cache PYTHONDONTWRITEBYTECODE=1
cd $W/bedrock && python3 tools/build.py $S/bau/voll --ohne-ton > $S/bau/voll.log 2>&1; code=$?
echo "Bau: $code"; tail -3 $S/bau/voll.log | sed -E 's/^(.{400}).*/\1/'
[ $code = 0 ] || exit 1
python3 tools/check.py $S/bau/voll 2>&1 | grep -v Hinweis | tail -20 | sed -E 's/^(.{300}).*/\1/'
cd $S/bau && rm -rf /home/claude/werk/bau/grund_alt; [ -d grund ] && mv grund grund_alt; mv voll grund && rm -rf /home/claude/werk/bau/grund_alt && echo "Grundpaket getauscht: $(git -C $W log --oneline -1 | cat)"
