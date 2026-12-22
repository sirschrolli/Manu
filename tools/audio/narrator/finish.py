#!/usr/bin/env python3
"""
Letzter Schritt – die gewählten Takes zu fertigen Dateien der Mod machen (leichte Nachbearbeitung):

  * Intro: sounds/intro/narration_<de|en>_<NN>.ogg und die Sprechdauern in narrator/narration_timing.json
    (daraus berechnet build_audio.py danach Zeitplan und Musik: --only music mit dieser Datei im Arbeitsordner)
  * Kapitel: sounds/story/<id>_<de|en>.ogg und assets/kingdomsatwar/story/narration.json
  * mit "mehr" stattdessen die Zeilen aus lines_mehr.py: Augenblicke und Bosse (sounds/story/<id>_<de|en>.ogg) und die
    vorgelesenen Seiten der Chronik (sounds/story/page_<id>_<de|en>.ogg); narration.json wird ergänzt

    python3 tools/audio/narrator/finish.py [ordner] [natur|studio|natural|epic] [mehr]

Standard-Ordner: build/narrator (darin lines/ aus stimme_c.py). Klangkette: „natur“ (seit 1.0 Beta 17: fast unbearbeitet, so hat
der Nutzer die Stimme gewählt); die übrigen gehören zu früheren Aufnahmen und brauchen sox. Benötigt ffmpeg.
"""
import json
import shutil
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
import build_audio  # noqa: E402
from lines import EXTRA  # noqa: E402


def main() -> None:
    folder = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("build/narrator")
    style = sys.argv[2] if len(sys.argv) > 2 else "natur"
    work = folder / "work"
    work.mkdir(parents=True, exist_ok=True)
    if "mehr" in sys.argv[3:]:
        print(f"Augenblicke und Bosse ({style}) ...", flush=True)
        build_audio.load_story(folder / "lines", work, style, EXTRA, 4)
        print("Seiten der Chronik ...", flush=True)
        build_audio.load_pages(folder / "lines", work, style, 4)
        print("Fertig.")
        return
    print(f"Intro ({style}) ...", flush=True)
    narr = build_audio.load_narration(folder / "lines", work, style)
    timing = {f"{k[0]}:{k[1]}": {"speech": v["speech"], "length": v["length"]} for k, v in narr.items()}
    (HERE / "narration_timing.json").write_text(json.dumps(timing, indent=1) + "\n", encoding="utf-8")
    print("Kapitel ...", flush=True)
    build_audio.load_story(folder / "lines", work, style)
    report = folder / "takes_report.json"
    if report.exists():
        shutil.copy(report, HERE / "takes_report.json")
    print("Fertig.")


if __name__ == "__main__":
    main()
