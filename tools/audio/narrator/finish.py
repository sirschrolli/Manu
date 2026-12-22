#!/usr/bin/env python3
"""
Schritt 3 – die gewählten Aufnahmen (waehlen.py) zu fertigen Dateien der Mod machen. Sie bleiben fast unbearbeitet, damit der Erzähler
nach einem Menschen klingt (tts.natur_narrator_chain: Atemzüge, ein kleiner Raum, eine Spur Wärme):

  * Intro: sounds/intro/narration_<de|en>_<NN>.ogg und die Sprechdauern in narrator/narration_timing.json (daraus berechnet
    build_audio.py danach Zeitplan und Musik: --only music mit dieser Datei im Arbeitsordner)
  * Kapitel, Augenblicke und Bosse: sounds/story/<id>_<de|en>.ogg; vorgelesene Seiten der Chronik: sounds/story/page_<id>_<de|en>.ogg;
    Dauern und Absätze in assets/kingdomsatwar/story/narration.json

    python3 tools/audio/narrator/finish.py ORDNER       (darin lines/ aus waehlen.py; braucht ffmpeg)
"""
import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
import build_audio  # noqa: E402
from lines import EXTRA  # noqa: E402


def main() -> None:
    folder = Path(sys.argv[1])
    lines, work = folder / "lines", folder / "work"
    print("Intro ...", flush=True)
    narr = build_audio.load_narration(lines, work)
    timing = {f"{k[0]}:{k[1]}": {"speech": v["speech"], "length": v["length"]} for k, v in narr.items()}
    (HERE / "narration_timing.json").write_text(json.dumps(timing, indent=1) + "\n", encoding="utf-8")
    print("Kapitel, Augenblicke und Bosse ...", flush=True)
    build_audio.load_story(lines, work)
    build_audio.load_story(lines, work, EXTRA, 4)
    print("Seiten der Chronik ...", flush=True)
    build_audio.load_pages(lines, work, 4)
    print("Fertig.")


if __name__ == "__main__":
    main()
