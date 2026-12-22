#!/usr/bin/env python3
"""
Schritt 4b (seit 1.0 Beta 17) – die Takes so wählen, wie der Nutzer es gehört haben möchte („Stimme C“).

In der Hörprobe standen dieselben Sätze in verschiedenen Aufnahmen nebeneinander. Gefallen haben die Takes, die etwas flotter
gesprochen sind und mehr Atem und Rauheit haben (niedrigeres Verhältnis von Klang zu Rauschen, HNR) – die sauberen, langsamen wirkten
künstlich. Darum: Erst müssen alle Wörter zu verstehen sein (Whisper-Bericht aus stimme_waehlen.py), dann gewinnt der Take, der
gegenüber den anderen derselben Zeile flotter und hauchiger ist. Stark aus dem Rahmen fallende Aufnahmen (abgeschnitten, gedehnt,
andere Stimmlage) scheiden aus.

    python3 tools/audio/narrator/stimme_c.py ORDNER_MIT_TAKES [weitere Ordner …] --ziel ORDNER/lines [--bericht takes_report*.json …]

Ergebnis: dieselben Dateinamen wie bei stimme_waehlen.py (für finish.py) und auswahl_c.json. Benötigt praat-parselmouth.
"""
from __future__ import annotations

import argparse
import json
import re
import shutil
import statistics
from pathlib import Path

import numpy as np


# Diese Aufnahmen standen in der gewählten Hörprobe; sie bleiben, wie sie sind
GEHOERT = {"de_01": "de_01_0.wav", "de_02": "de_02_0.wav", "story_town_founded_de": "story_town_founded_de_2.wav",
           "story_boss_schrolli_de": "story_boss_schrolli_de_2.wav", "story_first_death_de": "story_first_death_de_2.wav"}


def messen(datei: Path) -> dict:
    """Dauer der Rede, mittlere Tonhöhe und Klarheit (HNR) einer Aufnahme."""
    import parselmouth
    s = parselmouth.Sound(str(datei))
    x = s.values[0]
    huelle = np.convolve(np.abs(x), np.ones(960) / 960, "same")
    da = np.where(huelle > huelle.max() * 0.012)[0]
    tonhoehe = s.to_pitch_ac(time_step=0.01, pitch_floor=50, pitch_ceiling=320).selected_array["frequency"]
    hnr = s.to_harmonicity_cc(time_step=0.01, minimum_pitch=50).values
    stimmhaft = tonhoehe[tonhoehe > 0]
    return dict(dauer=float((da[-1] - da[0]) / s.sampling_frequency) if len(da) else float(s.duration),
                f0=float(np.median(stimmhaft)) if len(stimmhaft) else 0.0, hnr=float(np.mean(hnr[hnr > -100])))


def ziel(name: str) -> str:
    """Take-Name ohne Nummer → Dateiname für finish.py."""
    m = re.fullmatch(r"(de|en)_(\d\d)", name)
    return f"narration_raw_{m[1]}_{m[2]}.wav" if m else re.sub(r"^story_", "story_raw_", name) + ".wav"


def waehlen(ordner: list[Path], wer: dict[str, float]) -> dict[str, dict]:
    gruppen: dict[str, list[Path]] = {}
    for o in ordner:
        for f in sorted(o.rglob("*.wav")):
            m = re.fullmatch(r"(.+)_(\d)", f.stem)
            if m:
                gruppen.setdefault(m[1], []).append(f)
    werte = {f: messen(f) for dateien in gruppen.values() for f in dateien}
    lage = statistics.median(w["f0"] for w in werte.values() if w["f0"] > 0)
    aus = {}
    for name, dateien in sorted(gruppen.items()):
        verstanden = {f: wer.get(f.name, 0.0) for f in dateien}
        beste = min(verstanden.values())
        dauer = statistics.median(werte[f]["dauer"] for f in dateien)
        hnr = statistics.median(werte[f]["hnr"] for f in dateien)
        punkte = {}
        for f in dateien:
            w = werte[f]
            flott = (dauer - w["dauer"]) / dauer
            p = (hnr - w["hnr"]) + 7.0 * min(0.2, flott)
            p -= 40.0 * max(0.0, verstanden[f] - beste)              # Verständlichkeit geht vor
            p -= 30.0 * max(0.0, abs(flott) - 0.22)                  # abgeschnitten oder gedehnt
            p -= 0.08 * max(0.0, abs(w["f0"] - lage) - 22.0)         # klingt nach einem anderen Menschen
            punkte[f] = p
        sieger = max(dateien, key=lambda f: punkte[f] + (100.0 if f.name == GEHOERT.get(name) else 0.0))
        aus[name] = dict(datei=str(sieger), punkte=round(punkte[sieger], 2), wer=verstanden[sieger], **{k: round(v, 2) for k, v in werte[sieger].items()},
                         alle={f.name: round(punkte[f], 2) for f in dateien})
    return aus


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("ordner", nargs="+", type=Path)
    ap.add_argument("--ziel", type=Path, required=True)
    ap.add_argument("--bericht", nargs="*", type=Path, default=[])
    args = ap.parse_args()
    wer = {}
    for b in args.bericht:
        for zeile in json.loads(b.read_text(encoding="utf-8")).values():
            wer.update({t[0]: t[2] for t in zeile["all"]})
    wahl = waehlen(args.ordner, wer)
    args.ziel.mkdir(parents=True, exist_ok=True)
    for name, w in wahl.items():
        shutil.copy(w["datei"], args.ziel / ziel(name))
        print(f"{name}: {Path(w['datei']).name}  {w['dauer']:.1f} s, {w['f0']:.0f} Hz, HNR {w['hnr']:.1f}, WER {w['wer']}  {w['alle']}")
    (args.ziel.parent / "auswahl_c.json").write_text(json.dumps(wahl, indent=1, ensure_ascii=False), encoding="utf-8")


if __name__ == "__main__":
    main()
