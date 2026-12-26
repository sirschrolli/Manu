#!/usr/bin/env bash
# umzug.sh ALT.mcaddon NEU [SAMEN …] – geht beim Versionswechsel etwas verloren? Vor jeder Auslieferung laufen lassen, nachdem die neue Fassung gebaut ist.
#
#   ALT     die Fassung, die gerade draußen ist: genau die ausgelieferte Datei
#   NEU     der Ordner der neuen Fassung, wie build.py ihn hinterlässt (darin bp/ und rp/, mit oder ohne --packen); er wird nur gelesen
#   SAMEN   Weltsamen, je einer ein Lauf in der Cloud, alle zugleich (ohne Angabe 7 und 4711)
#
#   cd /home/claude/manu/bedrock
#   tools/umzug.sh /home/claude/werk/ausgabe/bedrock-1.0.4/KingdomsAtWar-Bedrock-1.0.4.mcaddon ORDNER_DER_NEUEN_FASSUNG
#
# Am Ende steht „UPDATE IN ORDNUNG“ (Rückgabe 0) oder „UPDATE NICHT IN ORDNUNG“ mit allem, was schlecht ist (Rückgabe 1); das Protokoll bleibt dann liegen.
# Rückgabe 2: Es wurde nichts geprüft (falsch aufgerufen, nicht gebaut, Cloud ohne Antwort).
#
# Was geschieht: In der alten Fassung leben Anna, Bert und Carl und hinterlassen alles, was man in Wochen sammelt (strecke/nachlass/hinterlassen.js). Danach
# läuft dieselbe Welt mit der neuen weiter (bds.sh: Ordner „vorher“), und bp/scripts/tests/lang/umzug.js sieht Stück für Stück nach.
# In den Akten der Welt steht dabei noch die alte Nummer, und die neue Fassung trägt ihre eigene: So zeigt der Server selbst, ob eine bestehende Welt sie überhaupt
# findet (nur die letzte Zahl darf steigen, README). Trägt NEU noch keine (ohne --packen gebaut), wird geprüft, als wäre sie die nächste nach ALT.
# NACHLASS=dungeon davor: Statt des ganzen Hausstands stecken vier Leute mitten in ihren Dungeons, und ein Schlund steht offen (strecke/nachlass/dungeon.js, danach
# sieht tests/lang/umzug_dungeon.js nach). Nötig, wenn sich an den Dungeons etwas geändert hat.
# Andere Wolke als die übliche: WOLKE=/pfad/bds_cloud.sh. Kommt in der neuen Fassung etwas dazu, das man sammeln kann, gehört es in hinterlassen.js und umzug.js.
set -uo pipefail
export PYTHONDONTWRITEBYTECODE=1
nichts() { echo "NICHTS GEPRÜFT: $*" >&2; exit 2; }
[ $# -ge 2 ] || { sed -n '2,/^# Rückgabe 2/p' "$0" | sed 's/^# \{0,1\}//'; exit 2; }
HIER=$(cd "$(dirname "$0")" && pwd); ALT=$(realpath -m "$1"); NEU=$(realpath -m "$2"); shift 2; SAMEN=("${@:-}"); [ -n "${SAMEN[0]}" ] || SAMEN=(7 4711)
WOLKE=${WOLKE:-/home/claude/werk/tools/bds_cloud.sh}
ALTES=${NACHLASS:-hinterlassen}; PROBE=umzug${NACHLASS:+_$NACHLASS}; [ -n "${NACHLASS:-}" ] && WENIGSTENS=50 || WENIGSTENS=100
[ -f "$HIER/strecke/nachlass/$ALTES.js" ] || nichts "strecke/nachlass/$ALTES.js gibt es nicht (NACHLASS=…)"
[ -f "$ALT" ] || nichts "$ALT gibt es nicht"
[ -f "$NEU/bp/manifest.json" ] && [ -f "$NEU/rp/manifest.json" ] || nichts "in $NEU liegt keine gebaute Fassung (bp/manifest.json und rp/manifest.json)"
[ -f "$WOLKE" ] || nichts "$WOLKE gibt es nicht (WOLKE=…)"
ORT=$(mktemp -d "$(dirname "$NEU")/umzug.XXXXXX") || nichts "kein Platz neben $NEU"      # (daneben, damit harte Verweise genügen)
trap 'rm -rf "${ORT:?}"' EXIT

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

# Die Nummer: Was schon hier nicht stimmt, braucht keine Cloud
NUMMER=$(python3 -I - "$FASSUNG" "$NEU/bp/manifest.json" "$NEU/rp/manifest.json" <<'PY'
import json, sys
old = [int(n) for n in sys.argv[1].split(".")]
bp, rp = (json.load(open(f, encoding="utf-8"))["header"]["version"] for f in sys.argv[2:])
new, text = [*old[:2], old[2] + 1] if bp == [1, 0, 0] else bp, lambda v: ".".join(map(str, v))
if bp != rp:
    sys.exit(f"Verhaltens- und Ressourcenpaket tragen verschiedene Nummern: {text(bp)} und {text(rp)}")
if new[:2] != old[:2]:
    sys.exit(f"Nummer {text(new)}: Eine Welt mit {text(old)} in den Akten findet sie nicht und startet OHNE Addon – nur die letzte Zahl darf steigen")
if new <= old:
    sys.exit(f"Nummer {text(new)}: Das Spiel ersetzt {text(old)} nur durch eine höhere")
print(text(new))
PY
) || { echo "UPDATE NICHT IN ORDNUNG"; exit 1; }

echo "baue die Probe über $NEU …"
python3 "$HIER/build.py" "$ORT" --grund "$NEU" --ohne-ton --nur keiner --proben "$PROBE" > "$ORT/bau.txt" 2>&1 || { tail -n 5 "$ORT/bau.txt"; nichts "die Probe lässt sich nicht bauen"; }
grep -q "tests/lang/$PROBE.js" "$ORT/bp/scripts/main.js" || nichts "die Probe ist nicht im Paket"
rm -f "$ORT/bp/contents.json" "$ORT/rp/contents.json"                                    # (das Verzeichnis des fertigen Pakets kennt die Proben nicht)
# (der Probenbau heißt immer 1.0.0: Er bekommt die Nummer, mit der die neue Fassung hinausgeht)
python3 -I - "$NUMMER" "$ORT/bp/manifest.json" "$ORT/rp/manifest.json" <<'PY' || nichts "die Nummer lässt sich nicht eintragen"
import json, os, sys
digits = [int(n) for n in sys.argv[1].split(".")]
for name in sys.argv[2:]:
    with open(name, encoding="utf-8") as file:
        data = json.load(file)
    for part in [data["header"], *data["modules"], *(d for d in data.get("dependencies", []) if "uuid" in d)]:
        part["version"] = digits
    os.remove(name)                                                                       # (vielleicht ein harter Verweis auf NEU: nicht hineinschreiben)
    with open(name, "w", encoding="utf-8") as file:
        json.dump(data, file, ensure_ascii=False, indent=2)
PY

mkdir "$VORHER/bp/scripts/hinterlassen"
cp "$HIER/strecke/nachlass/$ALTES.js" "$HIER/../bp/scripts/tests/lib/siedlung.js" "$HIER/../bp/scripts/tests/lib/abdruck.js" "$VORHER/bp/scripts/hinterlassen/"
sed -i 's#"\.\./\.\./#"../#' "$VORHER/bp/scripts/hinterlassen/siedlung.js" "$VORHER/bp/scripts/hinterlassen/abdruck.js"
printf '\nimport "./hinterlassen/%s.js";\n' "$ALTES" >> "$VORHER/bp/scripts/main.js"
printf '%s\n%s\n' '\[KAW\] NACHLASS ENDE' 480 > "$VORHER/muster"

echo "von $FASSUNG auf $NUMMER, Weltsamen ${SAMEN[*]}: läuft in der Cloud, etwa sechs Minuten und die Wartezeit dort …"
for samen in "${SAMEN[@]}"; do
  BETA=1 AKTE=$FASSUNG SAMEN=$samen bash "$WOLKE" "${PROBE}_$samen" "$ORT" 540 > "$ORT/lauf_$samen.txt" 2>&1 &
done
wait

# Gut ist ein Lauf nur, wenn die Welt die neue Nummer gefunden, die alte Fassung sie ganz gefüllt hat, die Probe zu Ende kam, nichts schlecht war und der Server mit
# der neuen nichts zu bemängeln hatte
SCHLECHT=0; OHNE=0
for samen in "${SAMEN[@]}"; do
  python3 -I - "$samen" "$ORT/lauf_$samen.txt" "$NUMMER" "$WENIGSTENS" <<'PY'
import re, sys
seed, text, number, least = sys.argv[1], open(sys.argv[2], encoding="utf-8", errors="replace").read(), sys.argv[3], int(sys.argv[4])
old, _, new = text.partition("[KAW] NACHHER")
found = re.search(r"PROBE Umzug [^:]*: (\d+) gut, (\d+) schlecht", new)
if not new:
    print(f"Samen {seed}: kein Protokoll")
    sys.exit(2)
packs = re.findall(r"Pack Stack - \[\d+\] Kingdoms at War.*?version: ([\d.]+)\)", new)
bad = [] if packs == [number] else [f"Die Welt mit der alten Nummer in den Akten lädt {'Fassung ' + ', '.join(packs) if packs else 'gar kein Addon'} statt {number}"]
bad += [line for line in old.splitlines() if " ERROR] " in line and "NACHLASS" in line]
if "NACHLASS ENDE" not in old:
    bad.append("Die alte Fassung ist mit dem Füllen der Welt nicht fertig geworden")
bad += [line for line in new.splitlines() if " ERROR] [" in line and "UMZUG SCHLECHT" not in line]
if not found:
    bad.append("Die Probe kam nicht zu Ende")
elif int(found[1]) < least:
    bad.append(f"nur {found[1]} Prüfungen, es müssen wenigstens {least} sein")
bad = list(dict.fromkeys(re.sub(r"^\[[^\]]*\] (\[Scripting\] )?", "", line)[:400] for line in bad))
print(f"Samen {seed}: {found[1] if found else 0} gut, {found[2] if found else '?'} schlecht, geladen {', '.join(packs) or 'nichts'}" + "".join(f"\n    {line}" for line in bad[:30]))
sys.exit(1 if bad or int(found[2]) else 0)
PY
  case $? in 0) ;; 2) OHNE=1 ;; *) SCHLECHT=1 ;; esac
done
[ $SCHLECHT$OHNE = 00 ] && { echo "UPDATE IN ORDNUNG"; exit 0; }
PROTOKOLL=$(mktemp -d /tmp/umzug_protokoll.XXXXXX); cp "$ORT"/lauf_*.txt "$PROTOKOLL"; echo "Protokolle: $PROTOKOLL"
[ $SCHLECHT = 1 ] && { echo "UPDATE NICHT IN ORDNUNG"; exit 1; }
nichts "die Cloud hat nicht geantwortet"
