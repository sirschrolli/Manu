#!/usr/bin/env python3
"""
Schritt 2 (seit 1.0 Beta 17) – die Kandidaten aus stimme_entwerfen.py messen und je Beschreibung den besten wählen.

Gewertet werden Verständlichkeit (Whisper), Hörqualität (DNSMOS), eine lebendige, nicht monotone Stimme (Tonhöhenbewegung) und
ein ruhiges Erzähltempo; eine Männerstimme soll tief sein. Ergebnis im Ordner: bewertung.json (alle Werte), best_<stimme>.wav
und .mp3 (zum Anhören) und chosen.wav – die Erzählerstimme (der beste männliche Erzähler, solange nichts anderes gewünscht ist).

    python3 tools/audio/narrator/stimme_bewerten.py ordner [--prefer koenig,erzaehler,weiser]
"""
from __future__ import annotations

import argparse
import json
import shutil
import subprocess
from pathlib import Path

from stimme_entwerfen import REFERENCE_TEXT
from stimme_messen import measure

MALE = ("koenig", "erzaehler", "weiser")


def score(m: dict, male: bool) -> float:
    lo, hi = (70, 135) if male else (140, 230)
    off = max(0.0, lo - m["f0"], m["f0"] - hi) / 20.0
    return round(m["mos"] + 0.5 * m["p808"] + 0.25 * min(m["f0std"], 4.5) - 6.0 * m.get("wer", 1.0)
                 - 0.6 * max(0.0, abs(m["rate"] - 2.3) - 0.5) - off, 3)


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("folder")
    ap.add_argument("--prefer", default="koenig,erzaehler,weiser")
    args = ap.parse_args()
    folder = Path(args.folder)
    rows = []
    for f in sorted(folder.glob("cand_*.wav")):
        voice = f.stem.split("_")[1]
        m = measure(f, REFERENCE_TEXT, "de")
        m.update(file=f.name, voice=voice, score=score(m, voice in MALE))
        rows.append(m)
        print(f"{f.name}: Wertung {m['score']} | MOS {m['mos']} | f0 {m['f0']} Hz ±{m['f0std']} HT | {m['rate']} W/s | "
              f"WER {m.get('wer')} | {m.get('heard', '')[:80]}", flush=True)
    rows.sort(key=lambda r: -r["score"])
    best = {}
    for r in rows:
        best.setdefault(r["voice"], r)
    for voice, r in best.items():
        shutil.copy(folder / r["file"], folder / f"best_{voice}.wav")
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(folder / r["file"]), "-b:a", "192k",
                        str(folder / f"best_{voice}.mp3")], check=True)
    prefer = [v for v in args.prefer.split(",") if v in best]
    chosen = max((best[v] for v in prefer), key=lambda r: r["score"]) if prefer else rows[0]
    shutil.copy(folder / chosen["file"], folder / "chosen.wav")
    (folder / "bewertung.json").write_text(json.dumps(dict(chosen=chosen["file"], voices=best, all=rows), indent=1, ensure_ascii=False),
                                           encoding="utf-8")
    print("Gewählt:", chosen["file"])


if __name__ == "__main__":
    main()
