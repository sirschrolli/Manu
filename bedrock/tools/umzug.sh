#!/usr/bin/env bash
# umzug.sh PAKET.mcaddon ORDNER – bereitet die Probe eines Updates vor: Neben ORDNER/bp (die neue Fassung, gebaut mit `--proben umzug`) entsteht ORDNER/vorher,
# das ist die frühere Fassung, wie sie ausgeliefert wurde – nur dass darin Anna und Bert leben und alles hinterlassen, was man in Wochen sammelt
# (strecke/nachlass/hinterlassen.js). Auf dem Server laufen dann beide nacheinander in derselben Welt (bds.sh), und tests/lang/umzug.js sieht nach, ob etwas fehlt:
#   python3 tools/build.py ZIEL --proben umzug && tools/umzug.sh KingdomsAtWar-Bedrock-1.0.3.mcaddon ZIEL && BETA=1 AKTE=1.0.3 tools/bds.sh ZIEL/bp "" 700
set -euo pipefail
HIER=$(cd "$(dirname "$0")" && pwd); ZIEL=$(realpath "$2")/vorher
[ -e "$ZIEL" ] && { echo "$ZIEL gibt es schon" >&2; exit 1; }
mkdir -p "$ZIEL"
python3 -I - "$(realpath "$1")" "$ZIEL" <<'PY'
import sys, zipfile
from pathlib import Path, PurePosixPath
box, out = zipfile.ZipFile(sys.argv[1]), Path(sys.argv[2], "bp")
root = next(PurePosixPath(n).parent for n in box.namelist() if n.endswith("manifest.json") and b'"script"' in box.read(n))      # das Verhaltenspaket
for name in box.namelist():
    path = PurePosixPath(name)
    if name.endswith("/") or root not in path.parents or ".." in path.parts:
        continue
    target = out.joinpath(*path.relative_to(root).parts)
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(box.read(name))
PY
mkdir "$ZIEL/bp/scripts/hinterlassen"
cp "$HIER/strecke/nachlass/hinterlassen.js" "$HIER/../bp/scripts/tests/lib/siedlung.js" "$ZIEL/bp/scripts/hinterlassen/"
sed -i 's#"\.\./\.\./#"../#' "$ZIEL/bp/scripts/hinterlassen/siedlung.js"
printf '\nimport "./hinterlassen/hinterlassen.js";\n' >> "$ZIEL/bp/scripts/main.js"
printf '%s\n%s\n' '\[KAW\] NACHLASS ENDE' 480 > "$ZIEL/muster"
