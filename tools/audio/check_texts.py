#!/usr/bin/env python3
"""
Prüft, ob die Texte des Erzählers überall gleich sind: tools/audio/lines.py (gesprochen) und die erzeugten Sprachdateien der Mod
(angezeigt), Deutsch und Englisch – und ob zu jeder Zeile eine Tondatei und ihre Dauer vorhanden sind.

    python3 tools/audio/check_texts.py [--ohne-ton]

Endet mit einem Fehler, sobald etwas nicht zusammenpasst. Mit --ohne-ton zählen nur die Texte (solange die Aufnahmen fehlen).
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
    sound = "--ohne-ton" not in sys.argv[1:]
    lang = {"de": json.loads((LANG / "de_de.json").read_text(encoding="utf-8")),
            "en": json.loads((LANG / "en_us.json").read_text(encoding="utf-8"))}
    durations = json.loads((ASSETS / "story/narration.json").read_text(encoding="utf-8"))["lines"]
    intro = json.loads((ASSETS / "intro/intro.json").read_text(encoding="utf-8"))["languages"]
    for code, name in (("de", "de_de"), ("en", "en_us")):
        if len(intro[name]["lines"]) != len(NARRATION):
            problems.append(f"intro.json hat {len(intro[name]['lines'])} Zeilen ({code}), lines.py {len(NARRATION)}")
        for i, line in enumerate(NARRATION, start=1):
            shown = lang[code].get(f"intro.kingdomsatwar.line{i}")
            if shown != line[code]:
                problems.append(f"Intro {code} {i}: angezeigt „{shown}“, gesprochen „{line[code]}“")
            if sound and not (ASSETS / f"sounds/intro/narration_{code}_{i:02d}.ogg").exists():
                problems.append(f"Intro {code} {i}: Tondatei fehlt")
        extra = f"intro.kingdomsatwar.line{len(NARRATION) + 1}"
        if extra in lang[code]:
            problems.append(f"Überzählige Zeile {extra} ({code})")
        for line in STORY:
            shown = lang[code].get(f"story.kingdomsatwar.narration.{line['id']}")
            if shown != line[code]:
                problems.append(f"Kapitel {line['id']} {code}: angezeigt „{shown}“, gesprochen „{line[code]}“")
            if sound and not (ASSETS / f"sounds/story/{line['id']}_{code}.ogg").exists():
                problems.append(f"Kapitel {line['id']} {code}: Tondatei fehlt")
            if sound and code not in durations.get(line["id"], {}):
                problems.append(f"Kapitel {line['id']} {code}: Dauer fehlt in story/narration.json")
    for problem in problems:
        print("FEHLER:", problem)
    if problems:
        sys.exit(1)
    print(f"OK: {len(NARRATION)} Intro-Zeilen und {len(STORY)} Kapitelzeilen stimmen überein (DE und EN).")


if __name__ == "__main__":
    main()
