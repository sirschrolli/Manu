#!/usr/bin/env bash
# umzug.sh ALT.mcaddon NEU [SAMEN …] – geht beim Versionswechsel etwas verloren? Vor jeder Auslieferung laufen lassen, nachdem die neue Fassung gebaut ist.
#
#   ALT     die Fassung, die gerade draußen ist: genau die ausgelieferte Datei
#   NEU     der Ordner der neuen Fassung, wie build.py ihn hinterlässt (darin bp/ und rp/, mit oder ohne --packen); er wird nur gelesen
#   SAMEN   Weltsamen, je einer ein Lauf in der Cloud, alle zugleich (ohne Angabe 7 und 4711)
#
#   cd /home/claude/manu/bedrock
#   tools/umzug.sh /home/claude/werk/ausgabe/bedrock-1.0.3/KingdomsAtWar-Bedrock-1.0.3.mcaddon ORDNER_DER_NEUEN_FASSUNG
#
# Am Ende steht „UPDATE IN ORDNUNG“ (Rückgabe 0) oder „UPDATE NICHT IN ORDNUNG“ mit allem, was schlecht ist (Rückgabe 1); das Protokoll bleibt dann liegen.
# Rückgabe 2: Es wurde nichts geprüft (falsch aufgerufen, nicht gebaut, Cloud ohne Antwort).
#
# Was geschieht: In der alten Fassung leben Anna, Bert und Carl und hinterlassen alles, was man in Wochen sammelt (strecke/nachlass/hinterlassen.js). Danach
# läuft dieselbe Welt mit der neuen weiter (bds.sh: Ordner „vorher“), und bp/scripts/tests/lang/umzug.js sieht Stück für Stück nach.
# Andere Wolke als die übliche: WOLKE=/pfad/bds_cloud.sh. Kommt in der neuen Fassung etwas dazu, das man sammeln kann, gehört es in hinterlassen.js und umzug.js.
set -uo pipefail
export PYTHONDONTWRITEBYTECODE=1
nichts() { echo "NICHTS GEPRÜFT: $*" >&2; exit 2; }
[ $# -ge 2 ] || { sed -n '2,/^# Rückgabe 2/p' "$0" | sed 's/^# \{0,1\}//'; exit 2; }
HIER=$(cd "$(dirname "$0")" && pwd); ALT=$(realpath -m "$1"); NEU=$(realpath -m "$2"); shift 2; SAMEN=("${@:-}"); [ -n "${SAMEN[0]}" ] || SAMEN=(7 4711)
WOLKE=${WOLKE:-/home/claude/werk/tools/bds_cloud.sh}
[ -f "$ALT" ] || nichts "$ALT gibt es nicht"
[ -f "$NEU/bp/manifest.json" ] || nichts "in $NEU liegt keine gebaute Fassung (bp/manifest.json fehlt)"
[ -f "$WOLKE" ] || nichts "$WOLKE gibt es nicht (WOLKE=…)"
ORT=$(mktemp -d "$(dirname "$NEU")/umzug.XXXXXX") || nichts "kein Platz neben $NEU"      # (daneben, damit harte Verweise genügen)
trap 'rm -rf "${ORT:?}"' EXIT

echo "baue die Probe über $NEU …"
python3 "$HIER/build.py" "$ORT" --grund "$NEU" --ohne-ton --nur keiner --proben umzug > "$ORT/bau.txt" 2>&1 || { tail -n 5 "$ORT/bau.txt"; nichts "die Probe lässt sich nicht bauen"; }
grep -q 'tests/lang/umzug.js' "$ORT/bp/scripts/main.js" || nichts "die Probe ist nicht im Paket"
rm -f "$ORT/bp/contents.json" "$ORT/rp/contents.json"                                    # (das Verzeichnis des fertigen Pakets kennt die Proben nicht)

VORHER=$ORT/vorher; mkdir -p "$VORHER"
FASSUNG=$(python3 -I - "$ALT" "$VORHER/bp" <<'PY'
import json, sys, zipfile
from pathlib import Path, PurePosixPath
box, out = zipfile.ZipFile(sys.argv[1]), Path(sys.argv[2])
root = next(PurePosixPath(n).parent for n in box.namelist() if n.endswith("manifest.json") and b'"script"' in box.read(n))      # das Verhaltenspaket
for name in box.namelist():
    path = PurePosixPath(name)
    if name.endswith("/") or root not in path.parents or ".." in path.parts:
        continue
    target = out.joinpath(*path.relative_to(root).parts)
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(box.read(name))
print(".".join(map(str, json.loads((out / "manifest.json").read_text(encoding="utf-8"))["header"]["version"])))
PY
) || nichts "$ALT lässt sich nicht auspacken"
mkdir "$VORHER/bp/scripts/hinterlassen"
cp "$HIER/strecke/nachlass/hinterlassen.js" "$HIER/../bp/scripts/tests/lib/siedlung.js" "$VORHER/bp/scripts/hinterlassen/"
sed -i 's#"\.\./\.\./#"../#' "$VORHER/bp/scripts/hinterlassen/siedlung.js"
printf '\nimport "./hinterlassen/hinterlassen.js";\n' >> "$VORHER/bp/scripts/main.js"
printf '%s\n%s\n' '\[KAW\] NACHLASS ENDE' 480 > "$VORHER/muster"

echo "von $FASSUNG auf $(python3 -c 'import json,sys; print(".".join(map(str, json.load(open(sys.argv[1]))["header"]["version"])))' "$NEU/bp/manifest.json"), Weltsamen ${SAMEN[*]}: läuft in der Cloud, etwa sechs Minuten und die Wartezeit dort …"
for samen in "${SAMEN[@]}"; do
  BETA=1 AKTE=$FASSUNG SAMEN=$samen bash "$WOLKE" "umzug_$samen" "$ORT" 540 > "$ORT/lauf_$samen.txt" 2>&1 &
done
wait

# Gut ist ein Lauf nur, wenn die alte Fassung die Welt ganz gefüllt hat, die Probe zu Ende kam, nichts schlecht war und der Server mit der neuen nichts zu bemängeln hatte
SCHLECHT=0; OHNE=0
for samen in "${SAMEN[@]}"; do
  python3 -I - "$samen" "$ORT/lauf_$samen.txt" <<'PY'
import re, sys
seed, text = sys.argv[1], open(sys.argv[2], encoding="utf-8", errors="replace").read()
old, _, new = text.partition("[KAW] NACHHER")
found = re.search(r"PROBE Umzug von der alten Fassung: (\d+) gut, (\d+) schlecht", new)
if not new:
    print(f"Samen {seed}: kein Protokoll")
    sys.exit(2)
bad = [line for line in old.splitlines() if " ERROR] " in line and "NACHLASS" in line]
if "NACHLASS ENDE" not in old:
    bad.append("Die alte Fassung ist mit dem Füllen der Welt nicht fertig geworden")
bad += [line for line in new.splitlines() if " ERROR] [" in line and "UMZUG SCHLECHT" not in line]
if not found:
    bad.append("Die Probe kam nicht zu Ende")
elif int(found[1]) < 100:
    bad.append(f"nur {found[1]} Prüfungen, es müssen über hundert sein")
bad = list(dict.fromkeys(re.sub(r"^\[[^\]]*\] (\[Scripting\] )?", "", line)[:400] for line in bad))
print(f"Samen {seed}: {found[1] if found else 0} gut, {found[2] if found else '?'} schlecht" + "".join(f"\n    {line}" for line in bad[:30]))
sys.exit(1 if bad or int(found[2]) else 0)
PY
  case $? in 0) ;; 2) OHNE=1 ;; *) SCHLECHT=1 ;; esac
done
[ $SCHLECHT$OHNE = 00 ] && { echo "UPDATE IN ORDNUNG"; exit 0; }
PROTOKOLL=$(mktemp -d /tmp/umzug_protokoll.XXXXXX); cp "$ORT"/lauf_*.txt "$PROTOKOLL"; echo "Protokolle: $PROTOKOLL"
[ $SCHLECHT = 1 ] && { echo "UPDATE NICHT IN ORDNUNG"; exit 1; }
nichts "die Cloud hat nicht geantwortet"
