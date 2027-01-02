#!/usr/bin/env python3
"""
Prüft, ob die Texte des Erzählers überall gleich sind: tools/audio/lines.py und die erzeugten Sprachdateien der Mod, Deutsch und Englisch.

    python3 tools/audio/check_texts.py

Endet mit einem Fehler, sobald etwas nicht zusammenpasst.
"""
import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from lines import NARRATION, STORY  # noqa: E402

ROOT = HERE.parent.parent
ASSETS = ROOT / "src/main/resources/assets/kingdomsatwar"
LANG = ROOT / "src/generated/resources/assets/kingdomsatwar/lang"


def main() -> None:
    problems = []
    lang = {"de": json.loads((LANG / "de_de.json").read_text(encoding="utf-8")),
            "en": json.loads((LANG / "en_us.json").read_text(encoding="utf-8"))}
    intro = json.loads((ASSETS / "intro/intro.json").read_text(encoding="utf-8"))["languages"]
    for code, name in (("de", "de_de"), ("en", "en_us")):
        if len(intro[name]["lines"]) != len(NARRATION):
            problems.append(f"intro.json hat {len(intro[name]['lines'])} Zeilen ({code}), lines.py {len(NARRATION)}")
        for i, line in enumerate(NARRATION, start=1):
            shown = lang[code].get(f"intro.kingdomsatwar.line{i}")
            if shown != line[code]:
                problems.append(f"Intro {code} {i}: im Spiel „{shown}“, in lines.py „{line[code]}“")
        extra = f"intro.kingdomsatwar.line{len(NARRATION) + 1}"
        if extra in lang[code]:
            problems.append(f"Überzählige Zeile {extra} ({code})")
        for line in STORY:
            shown = lang[code].get(f"story.kingdomsatwar.narration.{line['id']}")
            if shown != line[code]:
                problems.append(f"Kapitel {line['id']} {code}: im Spiel „{shown}“, in lines.py „{line[code]}“")
    for problem in problems:
        print("FEHLER:", problem)
    if problems:
        sys.exit(1)
    print(f"OK: {len(NARRATION)} Intro-Zeilen und {len(STORY)} Kapitelzeilen stimmen überein (DE und EN).")


if __name__ == "__main__":
    main()
