#!/usr/bin/env bash
# Alle Spieltests in einem echten Minecraft-Server (Bau auf GitHub). Mehr als 1600 Tests laufen dabei nebeneinander in derselben Welt; ab und zu kommt einer dem anderen in die Quere oder hat
# schlicht Pech. Deshalb läuft, was umfällt (höchstens acht), noch einmal ganz für sich allein. Erst wer auch dann scheitert, macht den Bau rot.
set -uo pipefail
mkdir -p ci-logs
./gradlew runGameTestServer --stacktrace 2>&1 | tee ci-logs/gametest.log && exit 0

mapfile -t names < <(grep -aoE 'GameTestServer\]: +- [a-z0-9_.-]+:[a-z0-9_/.-]+: ' ci-logs/gametest.log | sed -E 's/.* - ([a-z0-9_.-]+:[a-z0-9_\/.-]+): $/\1/' | sort -u)
if [ "${#names[@]}" -eq 0 ] || [ "${#names[@]}" -gt 8 ]; then
  echo "::error::${#names[@]} Spieltests sind umgefallen – das ist kein Zufall."
  exit 1
fi
bad=0
for name in "${names[@]}"; do
  echo "=== noch einmal allein: $name"
  if ./gradlew runGameTestServer -Ptests="$name" --stacktrace > "ci-logs/allein_${name#*:}.log" 2>&1; then
    echo "::warning::$name fiel im großen Lauf um und bestand allein."
  else
    grep -a 'GameTestServer\]: *- ' "ci-logs/allein_${name#*:}.log" | cut -c1-600
    echo "::error::$name scheitert auch allein."
    bad=1
  fi
done
exit "$bad"
