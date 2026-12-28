#!/usr/bin/env bash
# vollbau.sh – baut das ganze Paket ohne Ton, prüft es und tauscht es als Grundpaket ein (nur wenn der Bau gelang)
S=/home/claude/werk; B=/home/claude/manu/bedrock
exec 7> $S/locks/vollbau.lock; flock 7      # nie zwei zugleich: Sie bauen im selben Ordner
export KAW_CACHE=$S/bau/cache PYTHONDONTWRITEBYTECODE=1
cd $B && python3 tools/build.py $S/bau/voll --ohne-ton > $S/bau/voll.log 2>&1; code=$?
echo "Bau: $code"; tail -3 $S/bau/voll.log | sed -E 's/^(.{400}).*/\1/'
[ $code = 0 ] || exit 1
python3 tools/check.py $S/bau/voll 2>&1 | grep -v Hinweis | tail -20 | sed -E 's/^(.{300}).*/\1/'
sort $S/bau/voll/hinweise.txt | uniq -c | sort -rn | sed -E 's/^(.{200}).*/\1/' | head -14
cd $S/bau && rm -rf /home/claude/werk/bau/grund_alt; [ -d grund ] && mv grund grund_alt; mv voll grund && rm -rf /home/claude/werk/bau/grund_alt && echo "Grundpaket getauscht: $(git -C $B log --oneline -1 | cat)"
