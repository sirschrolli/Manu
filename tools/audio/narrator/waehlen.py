#!/usr/bin/env python3
"""
Schritt 2 (seit 1.0 Beta 17) – je Zeile des Erzählers die beste Aufnahme aus sprechen.py nehmen und so ablegen, wie finish.py sie braucht:

    waehlen.py ORDNER_MIT_AUFNAHMEN ZIEL/lines        (ORDNER darf mehrere Teile mit je einer bericht.json enthalten)

Am Ende stehen die Zeilen, die man sich anhören sollte: nicht ganz verstanden oder auffällig im Klang.
"""
import collections
import json
import sys
from pathlib import Path

import numpy as np
import soundfile as sf


def main() -> None:
    source, target = Path(sys.argv[1]), Path(sys.argv[2])
    target.mkdir(parents=True, exist_ok=True)
    lines = collections.defaultdict(list)
    for report in source.rglob("bericht.json"):
        for name, take in json.loads(report.read_text(encoding="utf-8")).items():
            if not take.get("weg"):
                lines[(take["id"], take["sprache"])].append((take["note"], report.parent / f"{name[:-4]}.flac", take))
    doubtful, chosen = [], collections.defaultdict(list)
    for (line, lang), takes in sorted(lines.items()):
        note, path, take = max(takes, key=lambda entry: entry[0])
        audio, rate = sf.read(path)
        name = f"narration_raw_{lang}_{line[6:]}.wav" if line.startswith("intro_") else f"story_raw_{line}_{lang}.wav"
        sf.write(target / name, audio, rate, subtype="PCM_16")
        chosen[lang].append(take)
        if take["wer"] > 0.12 or note < -3:
            doubtful.append((line, lang, take["wer"], note, take["gehoert"][:110]))
    for lang, takes in chosen.items():
        print(lang, len(takes), "Zeilen,", round(sum(take["dauer"] for take in takes) / 60, 1), "Minuten,",
              {key: round(float(np.mean([take[key] for take in takes])), 2) for key in ("wer", "f0", "umfang", "hnr", "jitter")})
    print("anhören:")
    for entry in doubtful:
        print("  ", *entry)


if __name__ == "__main__":
    main()
